package com.mypetlog.mypetlogapi.insurance.llm;

import com.mypetlog.ai.AiAutoConfiguration;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.pet.PetHealthRecord;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.mypetlogapi.config.InsuranceCacheConfig;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceClock;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceRecommendationService;
import com.mypetlog.mypetlogapi.insurance.service.PetInsurancePolicyService;
import com.mypetlog.mypetlogapi.insurance.service.RecommendationExplanationService;
import com.mypetlog.mypetlogapi.insurance.service.RecommendationRecorder;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetHealthRecordAPIRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.ai.model.tool.autoconfigure.ToolCallingAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Stage 2 end to end without a database: the real recommendation service, explanation service, Caffeine cache and the
 * real common-ai explainer (Spring AI, validation, timeout, circuit breaker) talk to a fake OpenAI-compatible server.
 * Repositories and the recorder are mocks.
 */
class InsuranceLlmExplanationTest {
    static final String VALID_TEXT = "말티즈 성견 기준으로 상해 보장과 수술 보장, 입원 보장을 함께 살펴볼 수 있습니다. "
            + "현재 조건에 맞는 공시 상품은 등록되어 있지 않으므로 필요한 보장 항목만 정리했습니다. "
            + "실제 보장 내용과 면책 조건은 보험사 공식 약관에서 확인해 주세요.";

    static FakeOpenAiServer server;
    private RecommendationRecorder recorder;
    private PetHealthRecordAPIRepository records;
    private PetInsurancePolicyAPIRepository policyRepo;
    private PetInsurancePolicyCoverageAPIRepository policyCoverageRepo;

    @BeforeAll
    static void start() throws IOException {
        server = new FakeOpenAiServer();
    }

    @AfterAll
    static void stop() {
        server.close();
    }

    @BeforeEach
    void reset() {
        server.requests.clear();
        server.hits.set(0);
        server.status = 200;
        server.delayMillis = 0;
        server.responseText = VALID_TEXT;
    }

    private ApplicationContextRunner runner(String... extra) {
        recorder = mock(RecommendationRecorder.class);
        var rules = mock(RecommendationRuleAPIRepository.class);
        when(rules.findActiveNewestFirst()).thenReturn(List.of(rule("v1", "NEED.BASE.CODES", "ACCIDENT,SURGERY,HOSPITALIZATION")));
        when(rules.findByRuleVersionAndDeletedAtIsNull("v1")).thenReturn(ruleValues());
        var coverage = mock(CoverageItemAPIRepository.class);
        when(coverage.findByCodeInAndDeletedAtIsNull(any())).thenReturn(List.of(
                CoverageItem.builder().code("ACCIDENT").name("상해 보장").build(),
                CoverageItem.builder().code("SURGERY").name("수술 보장").build(),
                CoverageItem.builder().code("HOSPITALIZATION").name("입원 보장").build(),
                CoverageItem.builder().code("PATELLA").name("슬개골 탈구").build()));
        records = mock(PetHealthRecordAPIRepository.class);
        policyRepo = mock(PetInsurancePolicyAPIRepository.class);
        policyCoverageRepo = mock(PetInsurancePolicyCoverageAPIRepository.class);
        var pets = mock(PetAPIRepository.class);
        PetBreed breed = PetBreed.builder().type(PetType.builder().code("DOG").name("개").build()).name("말티즈").build();
        breed.setId(11L);
        // The pet's own name is deliberately distinctive: it must never reach the LLM request.
        Pet pet = Pet.builder().breed(breed).name("비밀이름뽀삐").birthDate(LocalDate.now().minusYears(3)).build();
        when(pets.findById(anyLong())).thenReturn(java.util.Optional.of(pet));

        String[] base = {
                "com.mypetlog.ai.enabled=true",
                "com.mypetlog.ai.timeout=3s",
                "com.mypetlog.ai.models.explain=test-model",
                "com.mypetlog.ai.circuit-breaker.minimum-number-of-calls=100",
                "spring.ai.model.chat=openai",
                "spring.ai.model.embedding=none", "spring.ai.model.image=none", "spring.ai.model.audio.speech=none",
                "spring.ai.model.audio.transcription=none", "spring.ai.model.moderation=none",
                "spring.ai.openai.api-key=test-key-not-real",
                "spring.ai.openai.base-url=" + server.baseUrl() + "/v1",
                "spring.ai.openai.max-retries=0",
                "spring.cache.type=caffeine",
                "spring.cache.cache-names=" + InsuranceCacheConfig.EXPLANATION_CACHE,
                "spring.cache.caffeine.spec=maximumSize=100,expireAfterWrite=1h"};
        String[] all = java.util.stream.Stream.concat(java.util.Arrays.stream(base), java.util.Arrays.stream(extra))
                .toArray(String[]::new);
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(AiAutoConfiguration.class,
                        ToolCallingAutoConfiguration.class, ChatClientAutoConfiguration.class,
                        OpenAiChatAutoConfiguration.class, RestClientAutoConfiguration.class, CacheAutoConfiguration.class))
                .withUserConfiguration(InsuranceCacheConfig.class, RecommendationExplanationService.class,
                        InsuranceRecommendationService.class, PetInsurancePolicyService.class)
                .withBean(PetInsurancePolicyAPIRepository.class, () -> policyRepo)
                .withBean(PetInsurancePolicyCoverageAPIRepository.class, () -> policyCoverageRepo)
                .withBean(RecommendationRuleAPIRepository.class, () -> rules)
                .withBean(CoverageItemAPIRepository.class, () -> coverage)
                .withBean(PetAPIRepository.class, () -> pets)
                .withBean(PetHealthRecordAPIRepository.class, () -> records)
                .withBean(BreedRiskTagAPIRepository.class, () -> mock(BreedRiskTagAPIRepository.class))
                .withBean(InsuranceProductTermsAPIRepository.class, () -> mock(InsuranceProductTermsAPIRepository.class))
                .withBean(InsuranceProductCoverageAPIRepository.class, () -> mock(InsuranceProductCoverageAPIRepository.class))
                .withBean(InsuranceReviewAPIRepository.class, () -> mock(InsuranceReviewAPIRepository.class))
                .withBean(RecommendationRecorder.class, () -> recorder)
                .withBean(InsuranceClock.class, InsuranceClock::new)
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
                .withPropertyValues(all);
    }

    private static RecommendationRule rule(String version, String key, String value) {
        return RecommendationRule.builder().ruleVersion(version).ruleKey(key).ruleValue(value).active(true).build();
    }

    /** Same values as migrations V3 and V6 (rule set v2; the mocked version label stays v1). */
    private static List<RecommendationRule> ruleValues() {
        java.util.Map<String, String> v = new java.util.LinkedHashMap<>();
        v.put("NEED.BASE.CODES", "ACCIDENT,SURGERY,HOSPITALIZATION");
        v.put("NEED.BASE.IMPORTANCE", "MEDIUM");
        v.put("NEED.PUPPY.MAX_MONTHS", "12");
        v.put("NEED.PUPPY.CODES", "ACCIDENT");
        v.put("NEED.PUPPY.IMPORTANCE", "HIGH");
        v.put("NEED.SENIOR.MIN_YEARS.DOG", "7");
        v.put("NEED.SENIOR.MIN_YEARS.CAT", "10");
        v.put("NEED.SENIOR.CODES", "HEART,JOINT,DENTAL,URINARY,EYE");
        v.put("NEED.SENIOR.IMPORTANCE", "MEDIUM");
        v.put("SCORE.W_COVERAGE", "60");
        v.put("SCORE.W_RATE", "20");
        v.put("SCORE.W_DEDUCTIBLE", "10");
        v.put("SCORE.W_WAITING", "10");
        v.put("SCORE.POINTS.HIGH", "3");
        v.put("SCORE.POINTS.MEDIUM", "2");
        v.put("SCORE.POINTS.LOW", "1");
        v.put("SCORE.DEDUCTIBLE_CAP", "100000");
        v.put("SCORE.WAITING_CAP_DAYS", "90");
        v.put("SOURCE.STALE_DAYS", "180");
        v.put("RESULT.MAX_PRODUCTS", "5");
        v.put("HISTORY.LOOKBACK_MONTHS", "24");
        v.put("HISTORY.RECENT_MONTHS", "12");
        v.put("HISTORY.IMPORTANCE", "HIGH");
        v.put("HISTORY.CODES", "PATELLA");
        v.put("HISTORY.KEYWORDS.PATELLA", "슬개골,탈구");
        return v.entrySet().stream().map(e -> rule("v1", e.getKey(), e.getValue())).toList();
    }

    private void withService(ApplicationContextRunner runner, Consumer<InsuranceRecommendationService> test) {
        runner.run((AssertableApplicationContext ctx) -> {
            assertThat(ctx).hasNotFailed();
            test.accept(ctx.getBean(InsuranceRecommendationService.class));
        });
    }

    @Test
    void validLlmTextIsReturnedWithSourceLlmAndCachedForTheSameInput() {
        withService(runner(), service -> {
            InsuranceRecommendationDTO first = service.recommend(1L);
            InsuranceRecommendationDTO again = service.recommend(1L);

            assertThat(first.explanation().source()).isEqualTo("LLM");
            assertThat(first.explanation().text()).isEqualTo(VALID_TEXT);
            assertThat(again.explanation()).isEqualTo(first.explanation());
            assertThat(server.hits.get()).as("second call is served from the cache").isEqualTo(1);
            // The rule result is unchanged by the LLM: three base coverage needs from the engine.
            assertThat(first.coverageNeeds()).extracting(InsuranceRecommendationDTO.CoverageNeedDTO::code)
                    .containsExactly("ACCIDENT", "HOSPITALIZATION", "SURGERY");
            // Only derived facts are sent: breed, age band, coverage names; never the pet's own name.
            String body = server.requests.getFirst().body();
            assertThat(body).contains("말티즈").contains("상해 보장").contains("test-model").doesNotContain("비밀이름뽀삐");
        });
    }

    @Test
    void healthHistoryIsSentOnlyAsDerivedTagsAndNeverAsRecordText() {
        withService(runner(), service -> {
            when(records.findActiveByPetIdSince(eq(1L), any())).thenReturn(List.of(PetHealthRecord.builder()
                    .visitDate(LocalDate.now().minusMonths(2))
                    .diagnosis("슬개골 탈구 2기 SECRETDIAGNOSIS").treatment("SECRETTREATMENT 정복술")
                    .prescription("SECRETPRESCRIPTION").clinicName("SECRETCLINIC").build()));

            InsuranceRecommendationDTO withHistory = service.recommend(1L, true);

            String body = server.requests.getLast().body();
            assertThat(body).contains("최근 24개월 슬개골 탈구 관련 진료 있음").contains("기왕증으로 보장에서 제외될 수 있음")
                    .doesNotContain("SECRETDIAGNOSIS").doesNotContain("SECRETTREATMENT").doesNotContain("SECRETPRESCRIPTION")
                    .doesNotContain("SECRETCLINIC").doesNotContain("정복술").doesNotContain("2기");
            assertThat(withHistory.healthHistory().tags()).extracting(InsuranceRecommendationDTO.HistoryTagDTO::code)
                    .containsExactly("PATELLA");
            assertThat(withHistory.healthHistory().caution()).isTrue();
            assertThat(withHistory.coverageNeeds()).filteredOn(n -> n.code().equals("PATELLA"))
                    .singleElement().satisfies(n -> assertThat(n.source()).isEqualTo("HEALTH_HISTORY"));
            assertThat(withHistory.toString()).doesNotContain("SECRET").doesNotContain("정복술");

            // Flag off: the records are not read again, the request carries no history and gets its own cache entry.
            int hits = server.hits.get();
            InsuranceRecommendationDTO off = service.recommend(1L, false);
            assertThat(server.hits.get()).isEqualTo(hits + 1);
            assertThat(server.requests.getLast().body()).doesNotContain("관련 진료 있음");
            assertThat(off.healthHistory().tags()).isEmpty();
            verify(records, times(1)).findActiveByPetIdSince(any(), any());

            // Same flag and same derived tags: served from the cache.
            service.recommend(1L, true);
            assertThat(server.hits.get()).isEqualTo(hits + 1);
        });
    }

    @Test
    void fixedTextMentionsAppliedHistoryWhenTheModelIsOff() {
        withService(runner("com.mypetlog.ai.enabled=false", "spring.ai.model.chat=none"), service -> {
            when(records.findActiveByPetIdSince(eq(1L), any())).thenReturn(List.of(PetHealthRecord.builder()
                    .visitDate(LocalDate.now().minusMonths(2)).diagnosis("슬개골 탈구").build()));
            InsuranceRecommendationDTO dto = service.recommend(1L, true);
            assertThat(dto.explanation().source()).isEqualTo("FALLBACK");
            assertThat(dto.explanation().text()).contains("진료 기록").contains("슬개골 탈구").contains("기왕증");
        });
    }

    /** A free-form policy with distinctive typed names that must never reach the LLM; it covers SURGERY only. */
    private void givenFreeFormPolicyCoveringSurgery() {
        PetInsurancePolicy policy = PetInsurancePolicy.builder().insurerName("SECRETINSURER").productName("SECRETPRODUCT")
                .startDate(LocalDate.now().minusYears(1)).status(PolicyStatus.ACTIVE).build();
        policy.setId(70L);
        when(policyRepo.findByPetIdAndStatus(1L, PolicyStatus.ACTIVE)).thenReturn(List.of(policy));
        when(policyCoverageRepo.findActiveByPolicyIds(any())).thenReturn(List.of(PetInsurancePolicyCoverage.builder()
                .policy(policy).coverageItem(CoverageItem.builder().code("SURGERY").name("수술 보장").build()).build()));
    }

    @Test
    void gapIsSentAsCoverageNamesAndFlagsOnlyNeverTheTypedPolicyNames() {
        withService(runner(), service -> {
            givenFreeFormPolicyCoveringSurgery();

            InsuranceRecommendationDTO dto = service.recommend(1L);

            String body = server.requests.getLast().body();
            assertThat(body).contains("[등록한 보험 기준 보장 현황]").contains("수술 보장 | 보장 항목에 포함 | 대기기간 확인 불가")
                    .contains("상해 보장 | 등록한 보험에 포함되지 않음")
                    .doesNotContain("SECRETINSURER").doesNotContain("SECRETPRODUCT");
            assertThat(dto.coverageGap().hasActivePolicy()).isTrue();
            assertThat(dto.coverageGap().uncoveredCount()).isEqualTo(2);
            assertThat(dto.coverageGap().waitingUnknown()).isTrue();
            assertThat(dto.coverageGap().items()).extracting(InsuranceRecommendationDTO.GapItemDTO::code,
                            InsuranceRecommendationDTO.GapItemDTO::status)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("ACCIDENT", "UNCOVERED"),
                            org.assertj.core.groups.Tuple.tuple("HOSPITALIZATION", "UNCOVERED"),
                            org.assertj.core.groups.Tuple.tuple("SURGERY", "COVERED"));
            assertThat(dto.toString()).doesNotContain("SECRETINSURER").doesNotContain("SECRETPRODUCT");
        });
    }

    @Test
    void withoutAnActivePolicyTheRequestAndCacheEntryAreTheOnesFromBeforeAndTheGapIsEmpty() {
        withService(runner(), service -> {
            InsuranceRecommendationDTO dto = service.recommend(1L);
            assertThat(dto.coverageGap().hasActivePolicy()).isFalse();
            assertThat(dto.coverageGap().items()).isEmpty();
            assertThat(server.requests.getFirst().body()).doesNotContain("보장 현황]\\n");
        });
    }

    @Test
    void changingThePoliciesChangesTheCacheKeySoTheModelIsAskedAgain() {
        withService(runner(), service -> {
            service.recommend(1L);
            service.recommend(1L);
            assertThat(server.hits.get()).as("same input is cached").isEqualTo(1);

            givenFreeFormPolicyCoveringSurgery();
            service.recommend(1L);
            assertThat(server.hits.get()).as("a new policy is new input").isEqualTo(2);
            service.recommend(1L);
            assertThat(server.hits.get()).isEqualTo(2);

            // The owner ends the policy: back to the input without a gap, which is still cached from the first call.
            when(policyRepo.findByPetIdAndStatus(1L, PolicyStatus.ACTIVE)).thenReturn(List.of());
            InsuranceRecommendationDTO ended = service.recommend(1L);
            assertThat(ended.coverageGap().hasActivePolicy()).isFalse();
            assertThat(ended.coverageGap().items()).isEmpty();
            assertThat(server.hits.get()).isEqualTo(2);
        });
    }

    @Test
    void fixedTextMentionsTheGapWhenTheModelIsOff() {
        withService(runner("com.mypetlog.ai.enabled=false", "spring.ai.model.chat=none"), service -> {
            givenFreeFormPolicyCoveringSurgery();
            InsuranceRecommendationDTO dto = service.recommend(1L);
            assertThat(dto.explanation().source()).isEqualTo("FALLBACK");
            assertThat(dto.explanation().text()).contains("포함되어 있지 않은 항목은 상해 보장, 입원 보장입니다")
                    .contains("대기기간을 확인할 수 없는 항목은 수술 보장").doesNotContain("SECRET");
        });
    }

    @Test
    void newPetOrDifferentInputCallsTheModelAgain() {
        withService(runner(), service -> {
            service.recommend(1L);
            service.recommend(2L);
            assertThat(server.hits.get()).isEqualTo(2);
        });
    }

    @Test
    void recorderGetsExplanationSourceAndModelVersion() {
        runner().run(ctx -> {
            assertThat(ctx).hasNotFailed();
            var terms = ctx.getBean(InsuranceProductTermsAPIRepository.class);
            var product = InsuranceProduct.builder().name("가상 상품").providerName("가상보험사").build();
            product.setId(10L);
            var t = InsuranceProductTerms.builder().product(product).targetSpecies(TargetSpecies.BOTH)
                    .coverageRatePercent(70).sourceUrl("https://example.invalid/a").sourceCheckedAt(LocalDate.now())
                    .reviewStatus(ReviewStatus.PUBLISHED).build();
            when(terms.findPublishedForCustomers()).thenReturn(List.of(t));
            var covers = ctx.getBean(InsuranceProductCoverageAPIRepository.class);
            when(covers.findActiveByProductIds(any())).thenReturn(List.of(InsuranceProductCoverage.builder()
                    .product(product).coverageItem(CoverageItem.builder().code("SURGERY").name("수술 보장").build()).build()));
            server.responseText = VALID_TEXT.replace("현재 조건에 맞는 공시 상품은 등록되어 있지 않으므로 필요한 보장 항목만 정리했습니다.",
                    "가상 상품은 수술 보장을 충족하는 후보로 정리했습니다.");

            InsuranceRecommendationDTO dto = ctx.getBean(InsuranceRecommendationService.class).recommend(1L);

            assertThat(dto.explanation().source()).isEqualTo("LLM");
            ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
            verify(recorder).record(eq(1L), eq("v1"), anyList(), anyString(), text.capture(),
                    eq(ExplanationSource.LLM), eq("test-model"), any());
            assertThat(text.getValue()).isEqualTo(dto.explanation().text());
        });
    }

    @Test
    void forbiddenExpressionFromTheModelFallsBackToTheFixedText() {
        server.responseText = VALID_TEXT + " 지금 가입하세요.";
        assertFixedText();
    }

    @Test
    void inventedNumberFromTheModelFallsBackToTheFixedText() {
        server.responseText = VALID_TEXT.replace("상해 보장과", "상해 보장 5000만 원과");
        assertFixedText();
    }

    @Test
    void serverErrorFallsBackToTheFixedText() {
        server.status = 500;
        assertFixedText();
    }

    @Test
    void timeoutFallsBackToTheFixedText() {
        server.delayMillis = 6000;
        long start = System.nanoTime();
        assertFixedText("com.mypetlog.ai.timeout=1s");
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(5500);
    }

    @Test
    void openCircuitFallsBackWithoutCallingTheServer() {
        server.status = 500;
        withService(runner("com.mypetlog.ai.circuit-breaker.minimum-number-of-calls=3",
                "com.mypetlog.ai.circuit-breaker.sliding-window-size=3",
                "com.mypetlog.ai.circuit-breaker.wait-duration-in-open-state=60s"), service -> {
            for (long pet = 1; pet <= 3; pet++) {
                assertThat(service.recommend(pet).explanation().source()).isEqualTo("FALLBACK");
            }
            int hits = server.hits.get();
            server.status = 200;

            assertThat(service.recommend(4L).explanation().source()).isEqualTo("FALLBACK");
            assertThat(server.hits.get()).isEqualTo(hits);
        });
    }

    @Test
    void disabledAiUsesTheFixedTextWithoutCallingAnything() {
        withService(runner("com.mypetlog.ai.enabled=false", "spring.ai.model.chat=none"), service -> {
            InsuranceRecommendationDTO dto = service.recommend(1L);
            assertThat(dto.explanation().source()).isEqualTo("FALLBACK");
            assertThat(dto.explanation().text()).startsWith("반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 ");
            assertThat(server.hits.get()).isZero();
        });
    }

    private void assertFixedText(String... extra) {
        withService(runner(extra), service -> {
            InsuranceRecommendationDTO dto = service.recommend(1L);
            assertThat(dto.explanation().source()).isEqualTo("FALLBACK");
            assertThat(dto.explanation().text())
                    .startsWith("반려동물의 종·품종·나이를 기준으로 우선 살펴볼 보장 항목은 ")
                    .doesNotContain("지금 가입하세요").doesNotContain("5000");
            assertThat(dto.disclaimer()).isEqualTo(InsuranceRecommendationService.DISCLAIMER);
            // A rejected or failed LLM text is not cached: the next request asks the model again.
            int hits = server.hits.get();
            service.recommend(1L);
            assertThat(server.hits.get()).isGreaterThan(hits);
        });
    }

    @Test
    void sameBreedReviewNumbersReachLlmWithoutReviewTextOrAffectingScore() {
        runner().run(ctx -> {
            assertThat(ctx).hasNotFailed();
            var terms = ctx.getBean(InsuranceProductTermsAPIRepository.class);
            var product = InsuranceProduct.builder().name("가상 상품").providerName("가상보험사").build();
            product.setId(10L);
            var t = InsuranceProductTerms.builder().product(product).targetSpecies(TargetSpecies.BOTH)
                    .coverageRatePercent(70).sourceUrl("https://example.invalid/a").sourceCheckedAt(LocalDate.now())
                    .reviewStatus(ReviewStatus.PUBLISHED).build();
            when(terms.findPublishedForCustomers()).thenReturn(List.of(t));
            var covers = ctx.getBean(InsuranceProductCoverageAPIRepository.class);
            when(covers.findActiveByProductIds(any())).thenReturn(List.of(InsuranceProductCoverage.builder()
                    .product(product).coverageItem(CoverageItem.builder().code("SURGERY").name("수술 보장").build()).build()));

            InsuranceRecommendationService svc = ctx.getBean(InsuranceRecommendationService.class);
            int scoreWithoutReviews = svc.recommend(1L).products().getFirst().score();

            server.requests.clear();
            var reviewRepo = ctx.getBean(InsuranceReviewAPIRepository.class);
            var agg = new InsuranceReviewAPIRepository.ProductBreedAggregate() {
                public Long getProductId() { return 10L; }
                public long getReviewCount() { return 7L; }
                public Double getAverageRating() { return 4.42; }
                public long getPaidCount() { return 4L; }
                public long getPartialCount() { return 2L; }
                public long getDeniedCount() { return 1L; }
            };
            when(reviewRepo.aggregateByProductsAndBreed(any(), eq(11L))).thenReturn(List.of(agg));
            server.responseText = "말티즈 성견 기준으로 상해 보장과 수술 보장, 입원 보장을 함께 살펴볼 수 있습니다. "
                    + "가상 상품은 같은 품종 후기 7건 기준 평균 별점 4.4로 정리되어 있습니다. "
                    + "실제 보장 내용과 면책 조건은 보험사 공식 약관에서 확인해 주세요.";

            InsuranceRecommendationDTO withReviews = svc.recommend(1L);
            assertThat(withReviews.products().getFirst().score())
                    .as("review aggregates must never change recommendation score")
                    .isEqualTo(scoreWithoutReviews);
            assertThat(withReviews.explanation().source()).isEqualTo("LLM");
            String body = server.requests.getFirst().body();
            assertThat(body).contains("같은 품종 후기 집계").contains("후기 수: 7").contains("평균 별점: 4.4");
            verify(reviewRepo, never()).findVisibleByProductAndBreed(any(), any(), any());
        });
    }

    @Test
    void unknownPetStillGives404WithoutTouchingTheModel() {
        runner().run(ctx -> {
            when(ctx.getBean(PetAPIRepository.class).findById(99L)).thenReturn(java.util.Optional.empty());
            org.junit.jupiter.api.Assertions.assertThrows(CustomException.class,
                    () -> ctx.getBean(InsuranceRecommendationService.class).recommend(99L));
            assertThat(server.hits.get()).isZero();
        });
    }
}
