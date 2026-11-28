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
        HealthHistoryDTO healthHistory) {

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
}
