package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.ai.ExplanationRequest;
import com.mypetlog.ai.ExplanationResult;
import com.mypetlog.ai.RecommendationExplainer;
import com.mypetlog.entity.insurance.ExplanationSource;
import com.mypetlog.mypetlogapi.config.InsuranceCacheConfig;
import lombok.extern.log4j.Log4j2;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

/**
 * Explanation of a recommendation: asks the {@link RecommendationExplainer} (LLM) and falls back to the rule-based
 * fixed text. Only successful LLM texts are cached, so a transient failure is never remembered.
 * Cache key = petId + input hash + ruleVersion + modelVersion (design 6).
 */
@Log4j2
@Service
public class RecommendationExplanationService {

    /** @param modelVersion model that wrote the text; null when the fixed text was used. */
    public record Explanation(String text, ExplanationSource source, String modelVersion) {}

    private final RecommendationExplainer explainer;
    private final Cache cache;

    public RecommendationExplanationService(RecommendationExplainer explainer, CacheManager cacheManager) {
        this.explainer = explainer;
        this.cache = cacheManager.getCache(InsuranceCacheConfig.EXPLANATION_CACHE);
    }

    /**
     * @param request      derived facts only (no name, contact or health record can be expressed in the type)
     * @param fixedText    rule-based text used whenever the LLM text is unavailable or rejected
     */
    public Explanation explain(Long petId, String ruleVersion, ExplanationRequest request, Supplier<String> fixedText) {
        String model = explainer.modelVersion();
        if (model == null) {
            return new Explanation(fixedText.get(), ExplanationSource.FALLBACK, null);
        }
        String key = cacheKey(petId, request, ruleVersion, model);
        Explanation cached = cache == null ? null : cache.get(key, Explanation.class);
        if (cached != null) {
            return cached;
        }
        ExplanationResult result = explainer.explain(request);
        if (result.source() != ExplanationResult.Source.LLM) {
            return new Explanation(fixedText.get(), ExplanationSource.FALLBACK, null);
        }
        Explanation explanation = new Explanation(result.text(), ExplanationSource.LLM, model);
        if (cache != null) {
            cache.put(key, explanation);
        }
        return explanation;
    }

    static String cacheKey(Long petId, ExplanationRequest request, String ruleVersion, String modelVersion) {
        return petId + ":" + request.fingerprint() + ":" + ruleVersion + ":" + modelVersion;
    }
}
