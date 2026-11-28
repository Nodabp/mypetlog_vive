package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.ai.ExplanationRequest;
import com.mypetlog.ai.ExplanationRequest.AgeBand;
import com.mypetlog.ai.ExplanationRequest.Species;
import com.mypetlog.ai.ExplanationResult;
import com.mypetlog.ai.RecommendationExplainer;
import com.mypetlog.entity.insurance.ExplanationSource;
import com.mypetlog.mypetlogapi.insurance.service.RecommendationExplanationService.Explanation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationExplanationServiceTest {
    private static final ExplanationRequest REQUEST = new ExplanationRequest(
            new ExplanationRequest.PetProfile(Species.DOG, "말티즈", AgeBand.ADULT),
            List.of(new ExplanationRequest.CoverageNeed("PATELLA", "슬개골 보장", "HIGH", "품종 위험 태그")),
            List.of());

    /** Counts calls; returns the next configured result. */
    private static final class FakeExplainer implements RecommendationExplainer {
        final AtomicInteger calls = new AtomicInteger();
        String model = "model-a";
        ExplanationResult.Source source = ExplanationResult.Source.LLM;

        @Override
        public ExplanationResult explain(ExplanationRequest request) {
            calls.incrementAndGet();
            return new ExplanationResult("LLM 설명", source);
        }

        @Override
        public String modelVersion() {
            return model;
        }
    }

    private FakeExplainer explainer;
    private RecommendationExplanationService service;

    @BeforeEach
    void setUp() {
        explainer = new FakeExplainer();
        service = new RecommendationExplanationService(explainer, new ConcurrentMapCacheManager("insurance-explanations"));
    }

    @Test
    void usesFixedTextAndSkipsCacheWhenTheExplainerHasNoModel() {
        explainer.model = null;

        Explanation result = service.explain(1L, "v1", REQUEST, () -> "고정 문구");

        assertEquals(new Explanation("고정 문구", ExplanationSource.FALLBACK, null), result);
        assertEquals(0, explainer.calls.get());
    }

    @Test
    void llmTextIsCachedPerPetInputRuleAndModel() {
        Explanation first = service.explain(1L, "v1", REQUEST, () -> "고정 문구");
        Explanation again = service.explain(1L, "v1", REQUEST, () -> "고정 문구");

        assertEquals(new Explanation("LLM 설명", ExplanationSource.LLM, "model-a"), first);
        assertEquals(first, again);
        assertEquals(1, explainer.calls.get());

        service.explain(2L, "v1", REQUEST, () -> "고정 문구");      // other pet
        service.explain(1L, "v2", REQUEST, () -> "고정 문구");      // other rule version
        explainer.model = "model-b";
        service.explain(1L, "v1", REQUEST, () -> "고정 문구");      // other model version
        ExplanationRequest other = new ExplanationRequest(
                new ExplanationRequest.PetProfile(Species.DOG, "말티즈", AgeBand.SENIOR), REQUEST.coverageNeeds(), List.of());
        service.explain(1L, "v1", other, () -> "고정 문구");        // other input
        assertEquals(5, explainer.calls.get());
    }

    @Test
    void fallbackResultIsNotCachedSoARecoveredLlmIsUsedNextTime() {
        explainer.source = ExplanationResult.Source.FALLBACK;
        Explanation failed = service.explain(1L, "v1", REQUEST, () -> "고정 문구");
        assertEquals(new Explanation("고정 문구", ExplanationSource.FALLBACK, null), failed);

        explainer.source = ExplanationResult.Source.LLM;
        Explanation recovered = service.explain(1L, "v1", REQUEST, () -> "고정 문구");
        assertEquals(ExplanationSource.LLM, recovered.source());
        assertEquals(2, explainer.calls.get());
    }

    @Test
    void cacheKeyContainsPetInputRuleAndModel() {
        String key = RecommendationExplanationService.cacheKey(7L, REQUEST, "v1", "model-a");
        assertTrue(key.startsWith("7:" + REQUEST.fingerprint() + ":v1:model-a"));
        assertEquals(32, REQUEST.fingerprint().length());
    }
}
