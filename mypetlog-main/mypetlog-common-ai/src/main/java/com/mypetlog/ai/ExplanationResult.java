package com.mypetlog.ai;

/**
 * @param text   고객에게 보여줄 설명
 * @param source 설명 출처(LLM 또는 고정 문구 대체)
 */
public record ExplanationResult(String text, Source source) {

    public enum Source { LLM, FALLBACK }
}
