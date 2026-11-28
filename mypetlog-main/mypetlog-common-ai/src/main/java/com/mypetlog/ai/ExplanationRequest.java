package com.mypetlog.ai;

import java.util.List;

/**
 * 설명 생성 입력. 1단계 추천 API 결과(파생 정보)만 담는다.
 * 이름·사진·마이크로칩·연락처·건강 기록을 넣을 자리가 타입에 없다.
 *
 * @param pet           반려동물 파생 정보
 * @param coverageNeeds 규칙 엔진이 도출한 필요 보장 항목
 * @param products      규칙 엔진이 고른 후보 상품(없으면 빈 목록)
 * @param healthHistory 사용자가 반영을 켠 경우 진료 기록에서 서버가 도출한 태그(없으면 빈 목록).
 *                      진단·치료 원문은 담을 수 없고 보장 항목 이름과 기간만 담는다.
 */
public record ExplanationRequest(PetProfile pet, List<CoverageNeed> coverageNeeds, List<ProductCandidate> products,
                                 List<HealthHistoryTag> healthHistory) {

    public ExplanationRequest {
        if (pet == null) {
            throw new IllegalArgumentException("pet is required");
        }
        coverageNeeds = coverageNeeds == null ? List.of() : List.copyOf(coverageNeeds);
        products = products == null ? List.of() : List.copyOf(products);
        healthHistory = healthHistory == null ? List.of() : List.copyOf(healthHistory);
    }

    /** 진료 기록 반영을 쓰지 않는 요청. */
    public ExplanationRequest(PetProfile pet, List<CoverageNeed> coverageNeeds, List<ProductCandidate> products) {
        this(pet, coverageNeeds, products, List.of());
    }

    /**
     * 진료 기록에서 도출한 파생 정보 한 건. 예: "최근 24개월 슬개골 관련 진료 있음".
     *
     * @param coverageName 보장 항목 이름(진단명 원문이 아님)
     * @param windowMonths 반영 기간(개월)
     * @param recent       기왕증 주의 안내 대상이 되는 최근 진료인지
     */
    public record HealthHistoryTag(String coverageName, int windowMonths, boolean recent) {
        public HealthHistoryTag {
            if (coverageName == null || coverageName.isBlank()) {
                throw new IllegalArgumentException("coverageName is required");
            }
        }
    }

    /** 같은 입력이면 같은 값. 설명 캐시 키의 입력 해시(SHA-256 앞 32자리 16진수)로 쓴다. */
    public String fingerprint() {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest, 0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public enum Species {
        DOG("개"), CAT("고양이"), OTHER("기타");

        private final String label;

        Species(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum AgeBand {
        UNKNOWN("나이 미상"), YOUNG("어린 나이"), ADULT("성견·성묘 나이"), SENIOR("노령");

        private final String label;

        AgeBand(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** @param breedName 품종 이름(없으면 null). 반려동물 개인 이름이 아니다. */
    public record PetProfile(Species species, String breedName, AgeBand ageBand) {
        public PetProfile {
            if (species == null || ageBand == null) {
                throw new IllegalArgumentException("species and ageBand are required");
            }
        }
    }

    /** @param importance 규칙 엔진이 정한 중요도 표기(예: HIGH) */
    public record CoverageNeed(String code, String name, String importance, String reason) {
        public CoverageNeed {
            if (code == null || code.isBlank() || name == null || name.isBlank()) {
                throw new IllegalArgumentException("code and name are required");
            }
        }
    }

    public record ProductCandidate(String name, double score, List<String> matchedCoverageCodes) {
        public ProductCandidate {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("name is required");
            }
            matchedCoverageCodes = matchedCoverageCodes == null ? List.of() : List.copyOf(matchedCoverageCodes);
        }
    }
}
