package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.mypetlogapi.insurance.dto.InsurancePolicyDTO.*;
import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator.PolicyView;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Insurance a pet's owner says the pet already has. The caller must already have verified pet ownership; every policy
 * lookup is additionally scoped to the pet in the URL.
 */
@Service
@RequiredArgsConstructor
public class PetInsurancePolicyService {
    private final PetAPIRepository pets;
    private final PetInsurancePolicyAPIRepository policies;
    private final PetInsurancePolicyCoverageAPIRepository policyCoverages;
    private final CoverageItemAPIRepository coverageItems;
    private final InsuranceProductTermsAPIRepository terms;
    private final InsuranceProductCoverageAPIRepository productCoverages;
    private final InsuranceClock clock;

    @Transactional(readOnly = true)
    public PolicyListDTO list(Long petId) {
        requirePet(petId);
        return new PolicyListDTO(toDtos(policies.findAllByPetId(petId)), coverageOptions(), productOptions());
    }

    @Transactional
    public PolicyDTO create(Long petId, PolicyRequest request) {
        Pet pet = requirePet(petId);
        validateStart(request.startDate(), clock.today());
        InsuranceProduct product = resolveProduct(request.productId());
        String productName = product == null ? clean(request.productName()) : null;
        if (product == null && productName == null) throw new CustomException(ErrorCode.INVALID_INPUT);

        PetInsurancePolicy policy = policies.save(PetInsurancePolicy.builder().pet(pet).product(product)
                .insurerName(product == null ? clean(request.insurerName()) : null).productName(productName)
                .startDate(request.startDate()).status(PolicyStatus.ACTIVE).build());
        Set<String> codes = request.coverageCodes() != null ? new LinkedHashSet<>(request.coverageCodes())
                : defaultCodes(product);
        replaceCoverages(policy, codes);
        return toDtos(List.of(policy)).getFirst();
    }

    @Transactional
    public PolicyDTO update(Long petId, Long policyId, PolicyRequest request) {
        PetInsurancePolicy policy = requirePolicy(petId, policyId);
        if (policy.getStatus() != PolicyStatus.ACTIVE) throw new CustomException(ErrorCode.INSURANCE_POLICY_STATE_CONFLICT);
        validateStart(request.startDate(), clock.today());
        InsuranceProduct product = resolveProduct(request.productId());
        String productName = product == null ? clean(request.productName()) : null;
        if (product == null && productName == null) throw new CustomException(ErrorCode.INVALID_INPUT);

        policy.setProduct(product);
        policy.setInsurerName(product == null ? clean(request.insurerName()) : null);
        policy.setProductName(productName);
        policy.setStartDate(request.startDate());
        if (request.coverageCodes() != null) {
            replaceCoverages(policy, new LinkedHashSet<>(request.coverageCodes()));
        }
        return toDtos(List.of(policy)).getFirst();
    }

    @Transactional
    public PolicyDTO end(Long petId, Long policyId) {
        PetInsurancePolicy policy = requirePolicy(petId, policyId);
        if (policy.getStatus() != PolicyStatus.ACTIVE) throw new CustomException(ErrorCode.INSURANCE_POLICY_STATE_CONFLICT);
        policy.setStatus(PolicyStatus.ENDED);
        policy.setEndedOn(clock.today());
        return toDtos(List.of(policy)).getFirst();
    }

    /** ACTIVE policies of the pet as the gap calculator needs them. Joins the caller's transaction when there is one. */
    @Transactional(readOnly = true)
    public List<PolicyView> activePolicyViews(Long petId) {
        List<PetInsurancePolicy> active = policies.findByPetIdAndStatus(petId, PolicyStatus.ACTIVE);
        if (active == null || active.isEmpty()) return List.of();
        Map<Long, Set<String>> codes = codesByPolicy(active);
        Map<Long, Integer> waiting = waitingDaysByProduct(active);
        return active.stream().map(p -> new PolicyView(waitingEndsOn(p, waiting),
                codes.getOrDefault(p.getId(), Set.of()))).toList();
    }

    // ---- helpers ----

    private Pet requirePet(Long petId) {
        return pets.findById(petId).orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));
    }

    private PetInsurancePolicy requirePolicy(Long petId, Long policyId) {
        return policies.findByIdAndPetId(policyId, petId)
                .orElseThrow(() -> new CustomException(ErrorCode.INSURANCE_POLICY_NOT_FOUND));
    }

    private void validateStart(LocalDate start, LocalDate today) {
        if (start == null || start.isAfter(today) || start.isBefore(LocalDate.of(2000, 1, 1))) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
    }

    /** Only products customers can see (active product, PUBLISHED terms) can be chosen. */
    private InsuranceProduct resolveProduct(Long productId) {
        if (productId == null) return null;
        return terms.findPublishedForCustomers().stream().map(InsuranceProductTerms::getProduct)
                .filter(p -> p.getId().equals(productId)).findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_INPUT));
    }

    private static String clean(String value) {
        if (value == null) return null;
        String s = value.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        return s.isEmpty() ? null : s;
    }

    private Set<String> defaultCodes(InsuranceProduct product) {
        if (product == null) return Set.of();
        return productCoverages.findActiveByProductIds(List.of(product.getId())).stream()
                .map(c -> c.getCoverageItem().getCode()).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Makes the policy cover exactly {@code codes}: removed rows are soft deleted, re-added rows are restored. */
    private void replaceCoverages(PetInsurancePolicy policy, Set<String> codes) {
        Map<String, CoverageItem> items = codes.isEmpty() ? Map.of()
                : coverageItems.findByCodeInAndDeletedAtIsNull(codes).stream()
                .collect(Collectors.toMap(CoverageItem::getCode, i -> i));
        if (!items.keySet().containsAll(codes)) throw new CustomException(ErrorCode.INVALID_INPUT);
        Map<String, PetInsurancePolicyCoverage> existing = policyCoverages.findAllByPolicyId(policy.getId()).stream()
                .collect(Collectors.toMap(c -> c.getCoverageItem().getCode(), c -> c));
        LocalDateTime now = LocalDateTime.now();
        for (var e : existing.entrySet()) {
            boolean wanted = codes.contains(e.getKey());
            if (wanted && e.getValue().getDeletedAt() != null) e.getValue().setDeletedAt(null);
            if (!wanted && e.getValue().getDeletedAt() == null) e.getValue().setDeletedAt(now);
        }
        for (String code : codes) {
            if (!existing.containsKey(code)) {
                policyCoverages.save(PetInsurancePolicyCoverage.builder().policy(policy).coverageItem(items.get(code)).build());
            }
        }
        policyCoverages.flush();
    }

    private Map<Long, Set<String>> codesByPolicy(List<PetInsurancePolicy> list) {
        Map<Long, Set<String>> out = new HashMap<>();
        for (PetInsurancePolicyCoverage c : policyCoverages.findActiveByPolicyIds(ids(list))) {
            out.computeIfAbsent(c.getPolicy().getId(), k -> new LinkedHashSet<>()).add(c.getCoverageItem().getCode());
        }
        return out;
    }

    private static List<Long> ids(List<PetInsurancePolicy> list) {
        return list.stream().map(PetInsurancePolicy::getId).toList();
    }

    private Map<Long, Integer> waitingDaysByProduct(List<PetInsurancePolicy> list) {
        List<Long> productIds = list.stream().filter(p -> p.getProduct() != null).map(p -> p.getProduct().getId()).distinct().toList();
        if (productIds.isEmpty()) return Map.of();
        Map<Long, Integer> out = new HashMap<>();
        for (InsuranceProductTerms t : terms.findByProductIds(productIds)) {
            if (t.getWaitingPeriodDays() != null) out.put(t.getProduct().getId(), t.getWaitingPeriodDays());
        }
        return out;
    }

    /** Start date + waiting days; null when unknown (free-form policy, or the product states no waiting period). */
    private static LocalDate waitingEndsOn(PetInsurancePolicy p, Map<Long, Integer> waitingDays) {
        if (p.getProduct() == null) return null;
        Integer days = waitingDays.get(p.getProduct().getId());
        return days == null ? null : p.getStartDate().plusDays(days);
    }

    private List<PolicyDTO> toDtos(List<PetInsurancePolicy> list) {
        if (list.isEmpty()) return List.of();
        Map<Long, List<CoverageRefDTO>> coverages = new HashMap<>();
        for (PetInsurancePolicyCoverage c : policyCoverages.findActiveByPolicyIds(ids(list))) {
            coverages.computeIfAbsent(c.getPolicy().getId(), k -> new ArrayList<>())
                    .add(new CoverageRefDTO(c.getCoverageItem().getCode(), c.getCoverageItem().getName()));
        }
        Map<Long, Integer> waiting = waitingDaysByProduct(list);
        LocalDate today = clock.today();
        List<PolicyDTO> out = new ArrayList<>();
        for (PetInsurancePolicy p : list) {
            boolean active = p.getStatus() == PolicyStatus.ACTIVE;
            LocalDate ends = active ? waitingEndsOn(p, waiting) : null;
            boolean registered = p.getProduct() != null;
            out.add(new PolicyDTO(p.getId(), registered ? p.getProduct().getId() : null, registered,
                    registered ? p.getProduct().getProviderName() : p.getInsurerName(),
                    registered ? p.getProduct().getName() : p.getProductName(),
                    p.getStatus().name(), p.getStartDate(), p.getEndedOn(), coverages.getOrDefault(p.getId(), List.of()),
                    ends, active && ends == null, ends != null && ends.isAfter(today)));
        }
        return out;
    }

    private List<CoverageRefDTO> coverageOptions() {
        return coverageItems.findByDeletedAtIsNullOrderByIdAsc().stream()
                .map(i -> new CoverageRefDTO(i.getCode(), i.getName())).toList();
    }

    private List<ProductOptionDTO> productOptions() {
        List<InsuranceProductTerms> published = terms.findPublishedForCustomers();
        if (published.isEmpty()) return List.of();
        Map<Long, List<String>> codes = new HashMap<>();
        for (InsuranceProductCoverage c : productCoverages.findActiveByProductIds(
                published.stream().map(t -> t.getProduct().getId()).toList())) {
            codes.computeIfAbsent(c.getProduct().getId(), k -> new ArrayList<>()).add(c.getCoverageItem().getCode());
        }
        return published.stream().map(t -> new ProductOptionDTO(t.getProduct().getId(), t.getProduct().getName(),
                t.getProduct().getProviderName(), codes.getOrDefault(t.getProduct().getId(), List.of()),
                t.getWaitingPeriodDays())).toList();
    }
}
