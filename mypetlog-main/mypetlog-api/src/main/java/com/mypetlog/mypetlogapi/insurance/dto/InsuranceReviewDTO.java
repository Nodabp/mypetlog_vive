package com.mypetlog.mypetlogapi.insurance.dto;

import com.mypetlog.entity.insurance.ClaimStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Request and response contracts for insurance reviews. */
public final class InsuranceReviewDTO {
    private InsuranceReviewDTO() {}

    public record CreateInsuranceReviewRequest(
            @NotNull Long productId,
            @NotNull @Min(1) @Max(5) Integer rating,
            @Size(max = 2000) String content,
            ClaimStatus claimStatus,
            Long claimCoverageItemId) {}

    public record InsuranceReviewItemDTO(
            Long reviewId,
            Long productId,
            String authorNickname,
            Long breedId,
            String breedName,
            String ageBand,
            int rating,
            String claimStatus,
            Long claimCoverageItemId,
            String claimCoverageCode,
            String claimCoverageName,
            String content,
            LocalDateTime createdAt) {}

    public record CoveragePaidCountDTO(
            Long coverageItemId,
            String coverageCode,
            String coverageName,
            long count) {}

    public record CoverageItemOptionDTO(
            Long id,
            String code,
            String name) {}

    public record InsuranceReviewSummaryDTO(
            long totalCount,
            Double averageRating,
            Map<String, Long> claimStatusCounts,
            List<CoveragePaidCountDTO> coveragePaidCounts) {}

    public record InsuranceReviewListResponseDTO(
            Long productId,
            Long breedId,
            InsuranceReviewSummaryDTO summary,
            List<InsuranceReviewItemDTO> reviews,
            List<CoverageItemOptionDTO> availableCoverageItems,
            int page,
            int size,
            long totalElements,
            int totalPages,
            boolean hasNext) {}
}
