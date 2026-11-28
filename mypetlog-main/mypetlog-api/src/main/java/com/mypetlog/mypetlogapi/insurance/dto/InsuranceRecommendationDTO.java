package com.mypetlog.mypetlogapi.insurance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response of GET /api/user/pets/{petId}/insurance-recommendations (contract shared with the customer front end). */
public record InsuranceRecommendationDTO(
        Long petId,
        String ruleVersion,
        LocalDateTime generatedAt,
        String disclaimer,
        List<CoverageNeedDTO> coverageNeeds,
        List<ProductRecommendationDTO> products,
        ExplanationDTO explanation,
        HealthHistoryDTO healthHistory,
        CoverageGapDTO coverageGap) {

    /** Without a coverage gap section (no registered insurance considered). */
    public InsuranceRecommendationDTO(Long petId, String ruleVersion, LocalDateTime generatedAt, String disclaimer,
                                      List<CoverageNeedDTO> coverageNeeds, List<ProductRecommendationDTO> products,
                                      ExplanationDTO explanation, HealthHistoryDTO healthHistory) {
        this(petId, ruleVersion, generatedAt, disclaimer, coverageNeeds, products, explanation, healthHistory, CoverageGapDTO.none());
    }

    /** source is BREED, AGE, BASE or HEALTH_HISTORY. */
    public record CoverageNeedDTO(String code, String name, String importance, String reason, String source) {}

    /**
     * Health history that was applied to this result. Derived tags only (coverage code, label, latest visit month);
     * diagnosis and treatment text are never part of the response.
     *
     * @param requested whether the caller asked for the health history to be applied
     * @param caution   generic pre-existing-condition caution (terms carry no exclusion data)
     */
    public record HealthHistoryDTO(boolean requested, boolean caution, String cautionText, List<HistoryTagDTO> tags) {
        public static HealthHistoryDTO none(boolean requested) {
            return new HealthHistoryDTO(requested, false, null, List.of());
        }
    }

    /** @param latestVisitMonth yyyy-MM of the latest matching visit */
    public record HistoryTagDTO(String code, String label, String latestVisitMonth) {}

    public record ProductRecommendationDTO(
            Long productId,
            String name,
            String providerName,
            int score,
            List<String> matchedCoverageCodes,
            MoneyDTO monthlyPremiumFrom,
            Integer coverageRatePercent,
            String sourceUrl,
            LocalDate sourceCheckedAt,
            boolean staleSource) {}

    public record MoneyDTO(BigDecimal amount, String currency) {
        /** Drops the DECIMAL(19,4) padding so 32000.0000 is written as 32000. */
        public static MoneyDTO of(BigDecimal amount, String currency) {
            if (amount == null) return null;
            BigDecimal normalized = amount.stripTrailingZeros();
            if (normalized.scale() < 0) normalized = normalized.setScale(0);
            return new MoneyDTO(normalized, currency);
        }
    }

    public record ExplanationDTO(String text, String source) {}

    /**
     * Needed coverages (same engine input as coverageNeeds, honouring useHealthHistory) minus items covered by the owner's ACTIVE
     * policies. Rule based; the explanation text may be AI written but never changes these values.
     *
     * @param hasActivePolicy false when the pet has no ACTIVE policy (items are then empty, not "everything uncovered")
     * @param waitingUnknown  some covered item rests on a policy whose waiting period cannot be known (free-form policy)
     */
    public record CoverageGapDTO(boolean hasActivePolicy, List<GapItemDTO> items, int uncoveredCount, int waitingCount,
                                 boolean waitingUnknown, String note) {
        public static final String NOTE = "등록한 보험의 보장 항목 기준이며, 약관의 면책·한도·감액 조건은 반영하지 않았습니다.";

        public static CoverageGapDTO none() {
            return new CoverageGapDTO(false, List.of(), 0, 0, false, null);
        }
    }

    /** @param status COVERED, WAITING or UNCOVERED; waitingEndsOn only for WAITING; waitingUnknown only for COVERED items */
    public record GapItemDTO(String code, String name, String importance, String status, LocalDate waitingEndsOn,
                             boolean waitingUnknown) {}
}
