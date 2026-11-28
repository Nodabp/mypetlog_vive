package com.mypetlog.ai;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.io.Resource;

import com.mypetlog.ai.ExplanationRequest.CoverageNeed;
import com.mypetlog.ai.ExplanationRequest.ProductCandidate;
import com.mypetlog.ai.ExplanationRequest.ProductReviewStats;

/** 시스템 프롬프트(리소스 파일)와 사용자 메시지(근거 데이터)를 만든다. */
final class ExplanationPrompts {

    private static final int MAX_FIELD_LENGTH = 200;
    static final Pattern NUMBER = Pattern.compile("\\d+(?:,\\d{3})*(?:\\.\\d+)?");

    private ExplanationPrompts() {
    }

    static String loadSystemPrompt(Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read AI system prompt: " + resource, e);
        }
    }

    /** 근거 데이터 블록. 외부에서 온 문자열은 한 줄로 정리하고 길이를 제한한다. */
    static String userMessage(ExplanationRequest request) {
        StringBuilder sb = new StringBuilder("[반려동물]\n");
        var pet = request.pet();
        sb.append("종: ").append(pet.species().label()).append('\n');
        if (pet.breedName() != null && !pet.breedName().isBlank()) {
            sb.append("품종: ").append(clean(pet.breedName())).append('\n');
        }
        sb.append("나이 구간: ").append(pet.ageBand().label()).append("\n\n[필요 보장 항목]\n");
        if (request.coverageNeeds().isEmpty()) {
            sb.append("(없음)\n");
        }
        for (CoverageNeed n : request.coverageNeeds()) {
            sb.append("- ").append(clean(n.code())).append(" | ").append(clean(n.name()))
                    .append(" | 중요도: ").append(clean(n.importance()))
                    .append(" | 이유: ").append(clean(n.reason())).append('\n');
        }
        if (!request.healthHistory().isEmpty()) {
            sb.append("\n[진료 기록 요약]\n");
            for (var h : request.healthHistory()) {
                sb.append("- 최근 ").append(h.windowMonths()).append("개월 ").append(clean(h.coverageName()))
                        .append(" 관련 진료 있음\n");
            }
            if (request.healthHistory().stream().anyMatch(h -> h.recent())) {
                sb.append("- 안내: 기왕증으로 보장에서 제외될 수 있음(상품별 조건은 약관 확인 필요)\n");
            }
        }
        if (!request.coverageGap().isEmpty()) {
            sb.append("\n[등록한 보험 기준 보장 현황]\n");
            for (var g : request.coverageGap()) {
                sb.append("- ").append(clean(g.coverageName())).append(" | ").append(g.status().label());
                if (g.waitingUnknown()) {
                    sb.append(" | 대기기간 확인 불가");
                }
                sb.append('\n');
            }
        }
        sb.append("\n[후보 상품]\n");
        if (request.products().isEmpty()) {
            sb.append("(없음)\n");
        }
        for (ProductCandidate p : request.products()) {
            sb.append("- ").append(clean(p.name())).append(" | 점수: ").append(number(p.score()))
                    .append(" | 충족 보장: ")
                    .append(String.join(", ", p.matchedCoverageCodes().stream().map(ExplanationPrompts::clean).toList()))
                    .append('\n');
        }
        if (!request.sameBreedReviewStats().isEmpty()) {
            sb.append("\n[같은 품종 후기 집계]\n");
            for (ProductReviewStats s : request.sameBreedReviewStats()) {
                sb.append("- ").append(clean(s.productName()))
                        .append(" | 후기 수: ").append(s.reviewCount());
                if (s.averageRating() != null) {
                    sb.append(" | 평균 별점: ").append(number(s.averageRating()));
                }
                sb.append(" | 지급: ").append(s.paidCount())
                        .append(" | 일부지급: ").append(s.partialCount())
                        .append(" | 미지급: ").append(s.deniedCount())
                        .append('\n');
            }
        }
        return sb.toString();
    }

    /** 근거 데이터에 나타나는 숫자 토큰(쉼표 제거). 출력 검증에서 "근거에 있는 숫자"의 기준이 된다. */
    static Set<String> evidenceNumbers(ExplanationRequest request) {
        Set<String> numbers = new HashSet<>();
        Matcher m = NUMBER.matcher(userMessage(request));
        while (m.find()) {
            numbers.add(normalizeNumber(m.group()));
        }
        return numbers;
    }

    static String normalizeNumber(String raw) {
        String s = raw.replace(",", "");
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s;
    }

    static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        String s = value.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        return s.length() > MAX_FIELD_LENGTH ? s.substring(0, MAX_FIELD_LENGTH) : s;
    }
}
