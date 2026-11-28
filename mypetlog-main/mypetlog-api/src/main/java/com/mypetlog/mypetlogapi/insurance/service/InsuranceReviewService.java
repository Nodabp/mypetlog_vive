package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceReviewDTO.*;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.CoverageItemAPIRepository;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.InsuranceProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.InsuranceReviewAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InsuranceReviewService {
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_CONTENT_LENGTH = 2000;
    private static final int PUPPY_MAX_MONTHS = 12;
    private static final int SENIOR_MIN_YEARS_DOG = 7;
    private static final int SENIOR_MIN_YEARS_CAT = 10;

    private final InsuranceReviewAPIRepository reviews;
    private final InsuranceProductAPIRepository products;
    private final CoverageItemAPIRepository coverageItems;
    private final PetAPIRepository pets;
    private final InsuranceClock clock;

    @Transactional(readOnly = true)
    public InsuranceReviewListResponseDTO getProductReviews(Long productId, Long breedId, int page, int size) {
        if (productId == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        products.findByIdAndDeletedAtIsNull(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        Page<InsuranceReview> reviewPage = reviews.findVisibleByProductAndBreed(
                productId, breedId, PageRequest.of(safePage, safeSize));

        InsuranceReviewAPIRepository.RatingAggregate ratingAgg = reviews.aggregateRating(productId, breedId);
        long totalCount = ratingAgg == null ? 0L : ratingAgg.getTotalCount();
        Double averageRating = totalCount == 0L ? null : roundOneDecimal(ratingAgg.getAverageRating());

        Map<String, Long> claimCounts = new LinkedHashMap<>();
        for (ClaimStatus status : ClaimStatus.values()) {
            claimCounts.put(status.name(), 0L);
        }
        List<InsuranceReviewAPIRepository.ClaimStatusCount> rawClaimCounts = reviews.countByClaimStatus(productId, breedId);
        if (rawClaimCounts != null) {
            for (var row : rawClaimCounts) {
                if (row.getClaimStatus() != null) {
                    claimCounts.put(row.getClaimStatus().name(), row.getReviewCount());
                }
            }
        }

        List<InsuranceReviewAPIRepository.CoveragePaidCount> rawPaidCounts = reviews.countPaidByCoverageItem(productId, breedId);
        List<CoveragePaidCountDTO> coveragePaidCounts = rawPaidCounts == null ? List.of() : rawPaidCounts.stream()
                .map(c -> new CoveragePaidCountDTO(
                        c.getCoverageItemId(), c.getCoverageCode(), c.getCoverageName(), c.getPaidCount()))
                .toList();

        List<CoverageItem> catalog = coverageItems.findByDeletedAtIsNullOrderByIdAsc();
        List<CoverageItemOptionDTO> availableCoverages = catalog == null ? List.of() : catalog.stream()
                .map(ci -> new CoverageItemOptionDTO(ci.getId(), ci.getCode(), ci.getName()))
                .toList();

        InsuranceReviewSummaryDTO summary = new InsuranceReviewSummaryDTO(
                totalCount, averageRating, claimCounts, coveragePaidCounts);

        return new InsuranceReviewListResponseDTO(
                productId,
                breedId,
                summary,
                reviewPage.getContent().stream().map(this::toItemDto).toList(),
                availableCoverages,
                reviewPage.getNumber(),
                reviewPage.getSize(),
                reviewPage.getTotalElements(),
                reviewPage.getTotalPages(),
                reviewPage.hasNext());
    }

    /** Caller must already have verified that the pet belongs to the authenticated user via PetOwnership. */
    @Transactional
    public InsuranceReviewItemDTO createReview(Long petId, CreateInsuranceReviewRequest request) {
        validateRequest(request);

        Pet pet = pets.findById(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));
        InsuranceProduct product = products.findByIdAndDeletedAtIsNull(request.productId())
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        ClaimStatus claimStatus = request.claimStatus() == null ? ClaimStatus.NONE : request.claimStatus();
        CoverageItem claimCoverageItem = null;
        if (request.claimCoverageItemId() != null) {
            if (claimStatus == ClaimStatus.NONE) {
                throw new CustomException(ErrorCode.INVALID_INPUT);
            }
            claimCoverageItem = coverageItems.findByIdAndDeletedAtIsNull(request.claimCoverageItemId())
                    .orElseThrow(() -> new CustomException(ErrorCode.INVALID_INPUT));
        }

        Long authorId = pet.getOwner().getId();
        if (reviews.existsByAuthorIdAndProductId(authorId, product.getId())) {
            throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
        }

        InsuranceReview review = InsuranceReview.builder()
                .author(pet.getOwner())
                .product(product)
                .pet(pet)
                .breed(pet.getBreed())
                .ageBand(resolveAgeBand(pet, clock.today()))
                .rating(request.rating())
                .content(normalizeContent(request.content()))
                .claimStatus(claimStatus)
                .claimCoverageItem(claimCoverageItem)
                .visibility(ReviewVisibility.VISIBLE)
                .build();

        try {
            InsuranceReview saved = reviews.saveAndFlush(review);
            return toItemDto(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
        }
    }

    private static void validateRequest(CreateInsuranceReviewRequest request) {
        if (request == null || request.productId() == null || request.rating() == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        if (request.rating() < 1 || request.rating() > 5) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
        if (request.content() != null && request.content().length() > MAX_CONTENT_LENGTH) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }
    }

    static ReviewAgeBand resolveAgeBand(Pet pet, LocalDate today) {
        if (pet.getBirthDate() == null || pet.getBirthDate().isAfter(today)) {
            return ReviewAgeBand.UNKNOWN;
        }
        long months = ChronoUnit.MONTHS.between(pet.getBirthDate(), today);
        if (months <= PUPPY_MAX_MONTHS) {
            return ReviewAgeBand.PUPPY;
        }
        String species = null;
        if (pet.getBreed() != null && pet.getBreed().getType() != null && pet.getBreed().getType().getCode() != null) {
            species = pet.getBreed().getType().getCode().toUpperCase(Locale.ROOT);
        }
        if ("DOG".equals(species) && months >= SENIOR_MIN_YEARS_DOG * 12L) {
            return ReviewAgeBand.SENIOR;
        }
        if ("CAT".equals(species) && months >= SENIOR_MIN_YEARS_CAT * 12L) {
            return ReviewAgeBand.SENIOR;
        }
        return ReviewAgeBand.ADULT;
    }

    static Double roundOneDecimal(Double value) {
        if (value == null) return null;
        return Math.round(value * 10.0) / 10.0;
    }

    private static String normalizeContent(String content) {
        if (content == null) return null;
        String trimmed = content.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private InsuranceReviewItemDTO toItemDto(InsuranceReview r) {
        String nickname = r.getAuthor() == null || r.getAuthor().getNickname() == null || r.getAuthor().getNickname().isBlank()
                ? "보호자" : r.getAuthor().getNickname();
        return new InsuranceReviewItemDTO(
                r.getId(),
                r.getProduct().getId(),
                nickname,
                r.getBreed() == null ? null : r.getBreed().getId(),
                r.getBreed() == null ? null : r.getBreed().getName(),
                r.getAgeBand() == null ? ReviewAgeBand.UNKNOWN.name() : r.getAgeBand().name(),
                r.getRating(),
                r.getClaimStatus() == null ? ClaimStatus.NONE.name() : r.getClaimStatus().name(),
                r.getClaimCoverageItem() == null ? null : r.getClaimCoverageItem().getId(),
                r.getClaimCoverageItem() == null ? null : r.getClaimCoverageItem().getCode(),
                r.getClaimCoverageItem() == null ? null : r.getClaimCoverageItem().getName(),
                r.getContent(),
                r.getCreatedAt());
    }
}
