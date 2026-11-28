package com.mypetlog.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;

/**
 * LLM 출력 검증(copy guide §3·§4). 위반하면 사유 코드만 돌려준다(본문은 로그에 남기지 않는다).
 * 순서: 빈 값 → 서식 → 길이 → 문장 수 → 합쇼체 → 금지 표현(BAN-01~36) → 숫자 화이트리스트.
 */
public class ExplanationValidator {

    /** 모든 숫자 토큰(쉼표 구분 천 단위 허용). 근거에 없는 숫자는 금액·비율이 아니어도 거부한다(guide §4.2). */
    private static final Pattern NUMBER = ExplanationPrompts.NUMBER;
    /** 만·천·억 단위 환산 표기는 오계산 여지가 있어 금지(guide §4.2 권장). */
    private static final Pattern SCALED_UNIT = Pattern.compile("\\d\\s*(?:만|천|억)");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?。]+(?:\\s|$)");
    private static final Pattern TRAILING_MARKS = Pattern.compile("[\\s.!?。)\\]'\"”’]+$");
    private static final Pattern FORMALITY = Pattern.compile("(?:니다|니까|세요|십시오)$");
    private static final Pattern MARKDOWN_OR_LINK = Pattern.compile(
            "(?m)^\\s*(?:[#>*\\-•]|\\d+\\.)\\s|\\*\\*|`|\\[[^\\]]*]\\([^)]*\\)|(?i:https?://|www\\.)");
    private static final Pattern EMOJI = Pattern.compile("[\\p{So}\\p{Cs}]");

    private record Ban(String id, Pattern pattern) {
    }

    private final AiProperties.Validation config;
    private final List<Ban> bans;

    public ExplanationValidator(AiProperties.Validation config) {
        this.config = config;
        this.bans = loadBans(new DefaultResourceLoader().getResource(config.forbiddenExpressions()));
    }

    /** @return 위반 사유 코드, 통과면 empty */
    public Optional<String> violation(String text, ExplanationRequest request) {
        if (text == null || text.isBlank()) {
            return Optional.of("EMPTY");
        }
        String stripped = text.strip();
        if (stripped.contains("!") || stripped.matches("(?s).*\n\s*\n.*")
                || MARKDOWN_OR_LINK.matcher(stripped).find() || EMOJI.matcher(stripped).find()) {
            return Optional.of("FORMAT");
        }
        if (stripped.length() < config.minLength()) {
            return Optional.of("TOO_SHORT");
        }
        if (stripped.length() > config.maxLength()) {
            return Optional.of("TOO_LONG");
        }
        List<String> sentences = sentences(stripped);
        if (sentences.size() < config.minSentences()) {
            return Optional.of("TOO_FEW_SENTENCES");
        }
        if (sentences.size() > config.maxSentences()) {
            return Optional.of("TOO_MANY_SENTENCES");
        }
        for (String s : sentences) {
            if (!FORMALITY.matcher(TRAILING_MARKS.matcher(s).replaceAll("")).find()) {
                return Optional.of("TONE");
            }
        }
        List<String> banned = matchedBanIds(stripped);
        if (!banned.isEmpty()) {
            return Optional.of("FORBIDDEN_PHRASE:" + banned.getFirst());
        }
        if (SCALED_UNIT.matcher(stripped).find()) {
            return Optional.of("UNGROUNDED_NUMBER");
        }
        Set<String> allowed = ExplanationPrompts.evidenceNumbers(request);
        Matcher m = NUMBER.matcher(stripped);
        while (m.find()) {
            if (!allowed.contains(ExplanationPrompts.normalizeNumber(m.group()))) {
                return Optional.of("UNGROUNDED_NUMBER");
            }
        }
        return Optional.empty();
    }

    /** 평가 세트도 같은 기준으로 문장 수를 센다. */
    public static int countSentences(String text) {
        return text == null || text.isBlank() ? 0 : sentences(text.strip()).size();
    }

    /** 매칭된 금지 표현 ID 목록(BAN-xx). 정규화: 공백 하나로, 마크다운 강조 기호 제거, 대소문자 무시. */
    List<String> matchedBanIds(String text) {
        String normalized = text.replaceAll("\\s+", " ").replaceAll("[*_]", "");
        return bans.stream().filter(b -> b.pattern().matcher(normalized).find()).map(Ban::id).toList();
    }

    static List<String> sentences(String text) {
        List<String> result = new ArrayList<>();
        Matcher m = SENTENCE_END.matcher(text);
        int start = 0;
        while (m.find()) {
            result.add(text.substring(start, m.end()));
            start = m.end();
        }
        if (start < text.length() && !text.substring(start).isBlank()) {
            result.add(text.substring(start));
        }
        return result;
    }

    private static List<Ban> loadBans(Resource resource) {
        List<Ban> list = new ArrayList<>();
        try {
            for (String line : resource.getContentAsString(StandardCharsets.UTF_8).split("\\R")) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                int tab = line.indexOf('\t');
                if (tab < 0) {
                    throw new IllegalStateException("Invalid forbidden expression line (ID<TAB>regex): " + resource);
                }
                list.add(new Ban(line.substring(0, tab).strip(),
                        Pattern.compile(line.substring(tab + 1).strip(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read forbidden expressions: " + resource, e);
        }
        return List.copyOf(list);
    }
}
