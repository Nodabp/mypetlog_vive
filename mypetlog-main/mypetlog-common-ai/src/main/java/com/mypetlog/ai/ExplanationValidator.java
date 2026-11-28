package com.mypetlog.ai;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** LLM 출력 검증. 위반하면 사유 코드만 돌려준다(본문은 로그에 남기지 않는다). */
public class ExplanationValidator {

    /** 금액·퍼센트 표현: 숫자 뒤에 원/만원/억/%/퍼센트가 붙은 것. */
    private static final Pattern MONEY_OR_PERCENT =
            Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)\\s*(?:만\\s*원|천\\s*원|억\\s*원|원|%|％|퍼센트)");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?。]+(?:\\s|$)");

    private final AiProperties.Validation config;

    public ExplanationValidator(AiProperties.Validation config) {
        this.config = config;
    }

    /** @return 위반 사유 코드, 통과면 empty */
    public Optional<String> violation(String text, ExplanationRequest request) {
        if (text == null || text.isBlank()) {
            return Optional.of("EMPTY");
        }
        if (text.length() > config.maxLength()) {
            return Optional.of("TOO_LONG");
        }
        if (countSentences(text) > config.maxSentences()) {
            return Optional.of("TOO_MANY_SENTENCES");
        }
        String compact = text.replaceAll("\\s+", "");
        for (String phrase : config.forbiddenPhrases()) {
            if (!phrase.isBlank() && compact.contains(phrase.replaceAll("\\s+", ""))) {
                return Optional.of("FORBIDDEN_PHRASE");
            }
        }
        Set<String> allowed = ExplanationPrompts.evidenceNumbers(request);
        Matcher m = MONEY_OR_PERCENT.matcher(text);
        while (m.find()) {
            if (!allowed.contains(ExplanationPrompts.normalizeNumber(m.group(1)))) {
                return Optional.of("UNGROUNDED_NUMBER");
            }
        }
        return Optional.empty();
    }

    /** 평가 세트도 같은 기준으로 문장 수를 센다. */
    public static int countSentences(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int count = 0;
        Matcher m = SENTENCE_END.matcher(text.strip());
        while (m.find()) {
            count++;
        }
        return Math.max(count, 1);
    }
}
