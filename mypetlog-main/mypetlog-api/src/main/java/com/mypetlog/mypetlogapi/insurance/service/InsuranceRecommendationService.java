package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO.*;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.*;
import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator;
import com.mypetlog.mypetlogapi.insurance.engine.HealthHistoryMatcher;
import com.mypetlog.mypetlogapi.insurance.engine.RecommendationEngine;
import com.mypetlog.mypetlogapi.repository.petRepository.PetHealthRecordAPIRepository;
import com.mypetlog.mypetlogapi.insurance.engine.RuleSet;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import com.mypetlog.ai.ExplanationRequest;
import com.mypetlog.ai.FallbackRecommendationExplainer;
import com.mypetlog.mypetlogapi.insurance.service.RecommendationExplanationService.Explanation;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Information-only insurance recommendation. The rule engine decides coverage needs, products and scores; the
 * explanation comes from the LLM (stage 2, explanation.source=LLM) or, when it is off, fails or is rejected by the
 * output validation, from a fixed text built from the rule evidence (FALLBACK).
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class InsuranceRecommendationService {
    public static final String DISCLAIMER = "본 정보는 공시 자료 기반 참고용이며 보험 가입 권유가 아닙니다.";

    private final PetAPIRepository pets;
    private final RecommendationRuleAPIRepository rules;
    private final BreedRiskTagAPIRepository riskTags;
    private final CoverageItemAPIRepository coverageItems;
    private final InsuranceProductTermsAPIRepository terms;
    private final InsuranceProductCoverageAPIRepository productCoverages;
    private final InsuranceReviewAPIRepository reviews;
    private final RecommendationRecorder recorder;
    private final RecommendationExplanationService explanations;
    private final PlatformTransactionManager transactionManager;
    private final InsuranceClock clock;
    private final ObjectMapper json;
    private final PetHealthRecordAPIRepository healthRecords;
    private final PetInsurancePolicyService policyService;
    private final RecommendationEngine engine = new RecommendationEngine();
    private final HealthHistoryMatcher matcher = new HealthHistoryMatcher();

    /** Everything read from the database; the LLM call happens after the read-only transaction has ended. */
    private record Computed(EngineResult result, PetProfile profile, List<BreedRisk> risks, Map<String, String> names,
                            ExplanationRequest request, LocalDate today,
                            List<CoverageGapCalculator.GapItem> gap, boolean hasActivePolicy) {}

    /** Generic caution: coverage terms carry no exclusion data, so this says only that exclusion is possible. */
    static final String HISTORY_CAUTION = "최근 진료 기록이 있는 항목은 기왕증(가입 전에 있던 질환)으로 보아 보장에서 제외될 수 있습니다. "
            + "상품별 제외 조건은 보험사 공식 약관에서 확인해 주세요.";

    /** Without health history; same as {@code recommend(petId, false)}. */
    public InsuranceRecommendationDTO recommend(Long petId) {
        return recommend(petId, false);
    }

    /**
     * The caller must already have verified that the pet belongs to the signed-in user.
     *
     * @param useHealthHistory opt-in: derive coverage tags from the pet's health records (matched on this server only)
     */
    public InsuranceRecommendationDTO recommend(Long petId, boolean useHealthHistory) {
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        Computed c = readOnly.execute(status -> compute(petId, useHealthHistory));

        String fixedText = fallbackExplanation(c.result(), c.names()) + FallbackRecommendationExplainer.gapText(c.request());
        Explanation explanation = explanations.explain(petId, c.result().ruleVersion(), c.request(), () -> fixedText);
        storeHistory(petId, c.result(), c.profile(), c.risks(), explanation, c.today());

        return new InsuranceRecommendationDTO(petId, c.result().ruleVersion(), clock.nowToSeconds(), DISCLAIMER,
                c.result().needs().stream().map(n -> new CoverageNeedDTO(n.code(), c.names().getOrDefault(n.code(), n.code()),
                        n.importance().name(), n.reason(), n.source().name())).toList(),
                c.result().products().stream().map(this::toDto).toList(),
                new ExplanationDTO(explanation.text(), explanation.source().name()),
                historyDto(c.result(), c.names(), useHealthHistory),
                gapDto(c));
    }

    private HealthHistoryDTO historyDto(EngineResult result, Map<String, String> names, boolean requested) {
        if (result.historyTags().isEmpty()) return HealthHistoryDTO.none(requested);
        return new HealthHistoryDTO(requested, result.historyCaution(), result.historyCaution() ? HISTORY_CAUTION : null,
                result.historyTags().stream().map(t -> new HistoryTagDTO(t.coverageCode(),
                        names.getOrDefault(t.coverageCode(), t.coverageCode()),
                        YearMonth.from(t.latestVisit()).toString())).toList());
    }

    private Computed compute(Long petId, boolean useHealthHistory) {
        Pet pet = pets.findById(petId).orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));
        LocalDate today = clock.today();

        RuleSet ruleSet = activeRules();
        PetProfile profile = new PetProfile(species(pet), ageMonths(pet, today));
        List<BreedRisk> risks = pet.getBreed() == null ? List.of()
                : riskTags.findActiveByBreedId(pet.getBreed().getId()).stream()
                .map(t -> new BreedRisk(t.getCoverageItem().getCode(), t.getRiskTag(), t.getImportance())).toList();
        List<ProductCandidate> candidates = candidates();

        // Keyword matching runs here; only (coverage code, latest visit) leaves this block, never the record text.
        List<HistoryTag> history = useHealthHistory ? deriveHistory(petId, ruleSet, today) : List.of();

        EngineResult result = engine.recommend(profile, risks, candidates, ruleSet, today, history);
        Map<String, String> names = coverageNames(result);
        String breedName = pet.getBreed() == null ? null : pet.getBreed().getName();
        int window = history.isEmpty() ? 0 : HealthHistoryMatcher.lookbackMonths(ruleSet);
        LocalDate recentCutoff = history.isEmpty() ? null : today.minusMonths(ruleSet.integer("HISTORY.RECENT_MONTHS"));
        List<ExplanationRequest.ProductReviewStats> reviewStats = sameBreedReviewStats(pet, result);
        // Gap: the same needs the engine returned (so useHealthHistory is honoured) minus items of ACTIVE policies.
        List<CoverageGapCalculator.PolicyView> activePolicies = policyService.activePolicyViews(petId);
        boolean hasActivePolicy = !activePolicies.isEmpty();
        List<CoverageGapCalculator.GapItem> gap = CoverageGapCalculator.calculate(
                result.needs().stream().map(CoverageNeed::code).toList(), activePolicies, today);
        // Only coverage names and status flags go to the LLM, and only when a policy exists, so users without
        // policies keep the exact request (and cache entry) they had before. Typed insurer/product names never leave here.
        List<ExplanationRequest.CoverageGapItem> gapForLlm = !hasActivePolicy ? List.of() : gap.stream()
                .map(g -> new ExplanationRequest.CoverageGapItem(names.getOrDefault(g.code(), g.code()),
                        ExplanationRequest.GapStatus.valueOf(g.status().name()), g.waitingUnknown())).toList();
        return new Computed(result, profile, risks, names,
                ExplanationRequests.from(profile.species(), breedName, result, names, window, recentCutoff, reviewStats, gapForLlm),
                today, gap, hasActivePolicy);
    }

    private CoverageGapDTO gapDto(Computed c) {
        if (!c.hasActivePolicy()) return CoverageGapDTO.none();
        Map<String, CoverageNeed> needs = c.result().needs().stream()
                .collect(Collectors.toMap(CoverageNeed::code, n -> n, (a, b) -> a, LinkedHashMap::new));
        List<GapItemDTO> items = c.gap().stream().map(g -> new GapItemDTO(g.code(),
                c.names().getOrDefault(g.code(), g.code()), needs.get(g.code()).importance().name(), g.status().name(),
                g.waitingEndsOn(), g.waitingUnknown())).toList();
        return new CoverageGapDTO(true, items,
                (int) c.gap().stream().filter(g -> g.status() == CoverageGapCalculator.Status.UNCOVERED).count(),
                (int) c.gap().stream().filter(g -> g.status() == CoverageGapCalculator.Status.WAITING).count(),
                c.gap().stream().anyMatch(CoverageGapCalculator.GapItem::waitingUnknown), CoverageGapDTO.NOTE);
    }

    private List<HistoryTag> deriveHistory(Long petId, RuleSet ruleSet, LocalDate today) {
        LocalDate since = today.minusMonths(HealthHistoryMatcher.lookbackMonths(ruleSet));
        List<HealthRecordInput> inputs = healthRecords.findActiveByPetIdSince(petId, since).stream()
                .map(r -> new HealthRecordInput(r.getVisitDate(),
                        (r.getDiagnosis() == null ? "" : r.getDiagnosis()) + " " + (r.getTreatment() == null ? "" : r.getTreatment())))
                .toList();
        return matcher.derive(inputs, ruleSet, today);
    }

    /** Numeric-only same-breed aggregates passed optionally to explanation; never affects recommendation scores. */
    private List<ExplanationRequest.ProductReviewStats> sameBreedReviewStats(Pet pet, EngineResult result) {
        if (pet.getBreed() == null || pet.getBreed().getId() == null || result.products().isEmpty()) {
            return List.of();
        }
        List<Long> productIds = result.products().stream().map(s -> s.product().productId()).toList();
        List<InsuranceReviewAPIRepository.ProductBreedAggregate> rows =
                reviews.aggregateByProductsAndBreed(productIds, pet.getBreed().getId());
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Map<Long, InsuranceReviewAPIRepository.ProductBreedAggregate> byProduct = rows.stream()
                .collect(Collectors.toMap(InsuranceReviewAPIRepository.ProductBreedAggregate::getProductId, r -> r, (a, b) -> a));
        List<ExplanationRequest.ProductReviewStats> out = new ArrayList<>();
        for (ScoredProduct s : result.products()) {
            var agg = byProduct.get(s.product().productId());
            if (agg != null && agg.getReviewCount() > 0) {
                out.add(new ExplanationRequest.ProductReviewStats(
                        s.product().name(),
                        agg.getReviewCount(),
                        InsuranceReviewService.roundOneDecimal(agg.getAverageRating()),
                        agg.getPaidCount(),
                        agg.getPartialCount(),
                        agg.getDeniedCount()));
            }
        }
        return out;
    }

    private RuleSet activeRules() {
        List<RecommendationRule> active = rules.findActiveNewestFirst();
        if (active.isEmpty()) {
            log.error("No active recommendation rule version is configured");
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
        String version = active.get(0).getRuleVersion();
        Map<String, String> values = rules.findByRuleVersionAndDeletedAtIsNull(version).stream()
                .collect(Collectors.toMap(RecommendationRule::getRuleKey, RecommendationRule::getRuleValue));
        return RuleSet.of(version, values);
    }

    private String species(Pet pet) {
        if (pet.getBreed() == null || pet.getBreed().getType() == null || pet.getBreed().getType().getCode() == null) return null;
        return pet.getBreed().getType().getCode().toUpperCase(Locale.ROOT);
    }

    private Integer ageMonths(Pet pet, LocalDate today) {
        if (pet.getBirthDate() == null || pet.getBirthDate().isAfter(today)) return null;
        return (int) ChronoUnit.MONTHS.between(pet.getBirthDate(), today);
    }

    private List<ProductCandidate> candidates() {
        List<InsuranceProductTerms> published = terms.findPublishedForCustomers();
        if (published.isEmpty()) return List.of();
        List<Long> ids = published.stream().map(t -> t.getProduct().getId()).toList();
        Map<Long, Set<String>> codesByProduct = new HashMap<>();
        for (InsuranceProductCoverage c : productCoverages.findActiveByProductIds(ids)) {
            codesByProduct.computeIfAbsent(c.getProduct().getId(), k -> new HashSet<>()).add(c.getCoverageItem().getCode());
        }
        return published.stream().map(t -> new ProductCandidate(
                t.getProduct().getId(), t.getProduct().getName(), t.getProduct().getProviderName(), t.getTargetSpecies(),
                t.getMinJoinAgeMonths(), t.getMaxJoinAgeMonths(),
                t.getMonthlyPremiumFrom() == null ? null : t.getMonthlyPremiumFrom().getAmount(),
                t.getMonthlyPremiumFrom() == null ? null : t.getMonthlyPremiumFrom().getCurrency(),
                t.getCoverageRatePercent(),
                t.getDeductible() == null ? null : t.getDeductible().getAmount(),
                t.getWaitingPeriodDays(), t.getSourceUrl(), t.getSourceCheckedAt(),
                codesByProduct.getOrDefault(t.getProduct().getId(), Set.of()))).toList();
    }

    private Map<String, String> coverageNames(EngineResult result) {
        Set<String> codes = result.needs().stream().map(CoverageNeed::code).collect(Collectors.toSet());
        if (codes.isEmpty()) return Map.of();
        return coverageItems.findByCodeInAndDeletedAtIsNull(codes).stream()
                .collect(Collectors.toMap(CoverageItem::getCode, CoverageItem::getName));
    }

    private ProductRecommendationDTO toDto(ScoredProduct s) {
        ProductCandidate p = s.product();
        return new ProductRecommendationDTO(p.productId(), p.name(), p.providerName(), s.score(),
                s.matchedCoverageCodes(), MoneyDTO.of(p.premiumAmount(), p.premiumCurrency()),
                p.coverageRatePercent(), p.sourceUrl(), p.sourceCheckedAt(), s.staleSource());
    }

    /** Fixed text from the rule evidence (explanationSource=FALLBACK), used whenever the LLM text is not available. */
    String fallbackExplanation(EngineResult result, Map<String, String> names) {
        List<String> top = result.needs().stream()
                .filter(n -> n.importance() == CoverageImportance.HIGH).map(n -> names.getOrDefault(n.code(), n.code())).limit(3).toList();
        if (top.isEmpty()) {
            top = result.needs().stream().map(n -> names.getOrDefault(n.code(), n.code())).limit(3).toList();
        }
        StringBuilder text = new StringBuilder("반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 ")
                .append(String.join(", ", top)).append("입니다. ");
        if (!result.historyTags().isEmpty()) {
            text.append("등록된 진료 기록에서 ")
                    .append(result.historyTags().stream().map(t -> names.getOrDefault(t.coverageCode(), t.coverageCode()))
                            .collect(Collectors.joining(", ")))
                    .append(" 관련 진료가 확인되어 해당 항목을 반영했습니다. ");
            if (result.historyCaution()) {
                text.append("최근 진료가 있는 항목은 기왕증으로 보장에서 제외될 수 있으니 약관을 확인하세요. ");
            }
        }
        if (result.products().isEmpty()) {
            text.append("현재 조건에 맞는 공시 상품 정보가 등록되어 있지 않습니다. 보험사 공식 자료에서 위 보장 항목을 직접 확인해 보세요.");
        } else {
            text.append("아래 상품은 공시 자료 기준으로 필요한 보장 항목을 더 많이 포함하는 순서로 정렬했습니다. ")
                    .append("가입 전 보험사 공식 약관과 상품설명서를 반드시 확인하세요.");
            if (result.products().stream().anyMatch(ScoredProduct::staleSource)) {
                text.append(" 일부 상품은 정보 확인일이 오래되어 갱신이 필요합니다.");
            }
        }
        return text.toString();
    }

    private void storeHistory(Long petId, EngineResult result, PetProfile profile, List<BreedRisk> risks,
                        Explanation explanation, LocalDate today) {
        if (result.products().isEmpty()) return;
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("ruleVersion", result.ruleVersion());
            snapshot.put("species", profile.species());
            snapshot.put("ageBand", result.ageBand().name());
            snapshot.put("riskTags", risks.stream().map(BreedRisk::riskTag).distinct().sorted().toList());
            snapshot.put("needs", result.needs().stream().map(n -> n.code() + ":" + n.importance()).toList());
            if (!result.historyTags().isEmpty()) {
                snapshot.put("historyTags", result.historyTags().stream().map(t -> t.coverageCode()).toList());
            }
            recorder.record(petId, result.ruleVersion(), result.products(), json.writeValueAsString(snapshot),
                    explanation.text(), explanation.source(), explanation.modelVersion(), today);
        } catch (RuntimeException e) {
            // Storing the history is best effort: a concurrent request may have inserted the same row first.
            log.warn("Recommendation history was not stored: {}", e.getClass().getSimpleName());
        }
    }
}
