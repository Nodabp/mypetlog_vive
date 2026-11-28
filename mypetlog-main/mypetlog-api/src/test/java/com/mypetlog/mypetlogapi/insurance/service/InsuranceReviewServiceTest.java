package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceReviewDTO.CreateInsuranceReviewRequest;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.CoverageItemAPIRepository;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.InsuranceProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.InsuranceReviewAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InsuranceReviewServiceTest {
    private InsuranceReviewAPIRepository reviews;
    private InsuranceProductAPIRepository products;
    private CoverageItemAPIRepository coverageItems;
    private PetAPIRepository pets;
    private InsuranceReviewService service;

    private Users owner;
    private PetType dogType;
    private PetBreed maltese;
    private Pet pet;
    private InsuranceProduct product;
    private CoverageItem patella;

    @BeforeEach
    void setUp() {
        reviews = mock(InsuranceReviewAPIRepository.class);
        products = mock(InsuranceProductAPIRepository.class);
        coverageItems = mock(CoverageItemAPIRepository.class);
        pets = mock(PetAPIRepository.class);
        InsuranceClock clock = new InsuranceClock(Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneOffset.UTC));
        service = new InsuranceReviewService(reviews, products, coverageItems, pets, clock);

        owner = Users.builder().email("minji@example.invalid").nickname("민지집사").build();
        owner.setId(1L);
        dogType = PetType.builder().code("DOG").name("강아지").build();
        dogType.setId(1L);
        maltese = PetBreed.builder().type(dogType).name("말티즈").sizeGroup("SMALL").build();
        maltese.setId(2L);
        pet = Pet.builder().owner(owner).breed(maltese).name("초코").birthDate(LocalDate.of(2026, 5, 28)).build();
        pet.setId(3L);
        product = InsuranceProduct.builder().name("가상 펫플랜").providerName("가상손해보험").active(true).build();
        product.setId(10L);
        patella = CoverageItem.builder().code("PATELLA").name("슬개골 탈구").build();
        patella.setId(5L);
    }

    @Test
    void getProductReviewsAppliesBreedFilterAndComputesAggregatesAccurately() {
        when(products.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(product));
        InsuranceReview visibleReview = InsuranceReview.builder()
                .author(owner).product(product).pet(pet).breed(maltese).ageBand(ReviewAgeBand.PUPPY)
                .rating(5).claimStatus(ClaimStatus.PAID).claimCoverageItem(patella)
                .visibility(ReviewVisibility.VISIBLE).content("슬개골 청구 후 지급 완료되었습니다.")
                .build();
        visibleReview.setId(50L);
        when(reviews.findVisibleByProductAndBreed(eq(10L), eq(2L), any()))
                .thenReturn(new PageImpl<>(List.of(visibleReview)));
        when(reviews.aggregateRating(10L, 2L)).thenReturn(new InsuranceReviewAPIRepository.RatingAggregate() {
            public long getTotalCount() { return 3L; }
            public Double getAverageRating() { return 4.3333; }
        });
        when(reviews.countByClaimStatus(10L, 2L)).thenReturn(List.of(
                claimCount(ClaimStatus.PAID, 2L),
                claimCount(ClaimStatus.DENIED, 1L)));
        when(reviews.countPaidByCoverageItem(10L, 2L)).thenReturn(List.of(
                paidCount(5L, "PATELLA", "슬개골 탈구", 2L)));
        when(coverageItems.findByDeletedAtIsNullOrderByIdAsc()).thenReturn(List.of(patella));

        var result = service.getProductReviews(10L, 2L, 0, 10);

        assertThat(result.productId()).isEqualTo(10L);
        assertThat(result.breedId()).isEqualTo(2L);
        assertThat(result.summary().totalCount()).isEqualTo(3L);
        assertThat(result.summary().averageRating()).isEqualTo(4.3);
        assertThat(result.summary().claimStatusCounts())
                .containsEntry("NONE", 0L)
                .containsEntry("PAID", 2L)
                .containsEntry("PARTIAL", 0L)
                .containsEntry("DENIED", 1L);
        assertThat(result.summary().coveragePaidCounts()).hasSize(1);
        assertThat(result.summary().coveragePaidCounts().getFirst().coverageCode()).isEqualTo("PATELLA");
        assertThat(result.summary().coveragePaidCounts().getFirst().count()).isEqualTo(2L);
        assertThat(result.reviews()).hasSize(1);
        assertThat(result.reviews().getFirst().authorNickname()).isEqualTo("민지집사");
        assertThat(result.availableCoverageItems()).hasSize(1);
    }

    @Test
    void getProductReviewsReturnsNullAverageWhenEmpty() {
        when(products.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(product));
        when(reviews.findVisibleByProductAndBreed(eq(10L), isNull(), any())).thenReturn(new PageImpl<>(List.of()));
        when(reviews.aggregateRating(10L, null)).thenReturn(new InsuranceReviewAPIRepository.RatingAggregate() {
            public long getTotalCount() { return 0L; }
            public Double getAverageRating() { return null; }
        });
        when(reviews.countByClaimStatus(10L, null)).thenReturn(List.of());
        when(reviews.countPaidByCoverageItem(10L, null)).thenReturn(List.of());
        when(coverageItems.findByDeletedAtIsNullOrderByIdAsc()).thenReturn(List.of());

        var result = service.getProductReviews(10L, null, 0, 10);

        assertThat(result.summary().totalCount()).isZero();
        assertThat(result.summary().averageRating()).isNull();
        assertThat(result.summary().claimStatusCounts()).containsOnlyKeys("NONE", "PAID", "PARTIAL", "DENIED");
        assertThat(result.reviews()).isEmpty();
    }

    @Test
    void createReviewCapturesPetBreedAndAgeBandSnapshotWithVisibleDefault() {
        when(pets.findById(3L)).thenReturn(Optional.of(pet));
        when(products.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(product));
        when(coverageItems.findByIdAndDeletedAtIsNull(5L)).thenReturn(Optional.of(patella));
        when(reviews.existsByAuthorIdAndProductId(1L, 10L)).thenReturn(false);
        when(reviews.saveAndFlush(any())).thenAnswer(inv -> {
            InsuranceReview r = inv.getArgument(0);
            r.setId(99L);
            return r;
        });

        var saved = service.createReview(3L, new CreateInsuranceReviewRequest(
                10L, 4, "  슬개골 진료비를 청구했습니다.  ", ClaimStatus.PAID, 5L));

        ArgumentCaptor<InsuranceReview> captor = ArgumentCaptor.forClass(InsuranceReview.class);
        verify(reviews).saveAndFlush(captor.capture());
        InsuranceReview entity = captor.getValue();
        assertThat(entity.getPet()).isSameAs(pet);
        assertThat(entity.getBreed()).isSameAs(maltese);
        assertThat(entity.getAgeBand()).isEqualTo(ReviewAgeBand.PUPPY);
        assertThat(entity.getVisibility()).isEqualTo(ReviewVisibility.VISIBLE);
        assertThat(entity.getContent()).isEqualTo("슬개골 진료비를 청구했습니다.");
        assertThat(saved.reviewId()).isEqualTo(99L);
        assertThat(saved.ageBand()).isEqualTo("PUPPY");
        assertThat(saved.claimCoverageCode()).isEqualTo("PATELLA");
    }

    @Test
    void duplicateReviewIsRejectedByPreCheckAndConstraintViolation() {
        when(pets.findById(3L)).thenReturn(Optional.of(pet));
        when(products.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(product));
        when(reviews.existsByAuthorIdAndProductId(1L, 10L)).thenReturn(true);

        CustomException ex = assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 5, "중복", ClaimStatus.NONE, null)));
        assertEquals(ErrorCode.DUPLICATE_REVIEW, ex.getErrorCode());

        when(reviews.existsByAuthorIdAndProductId(1L, 10L)).thenReturn(false);
        when(reviews.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_insurance_reviews_author_product"));
        CustomException raceEx = assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 5, "동시 중복", ClaimStatus.NONE, null)));
        assertEquals(ErrorCode.DUPLICATE_REVIEW, raceEx.getErrorCode());
    }

    @Test
    void validatesRatingLengthAndCoverageItemConsistency() {
        assertEquals(ErrorCode.INVALID_INPUT, assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 0, "x", ClaimStatus.NONE, null))).getErrorCode());
        assertEquals(ErrorCode.INVALID_INPUT, assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 6, "x", ClaimStatus.NONE, null))).getErrorCode());
        assertEquals(ErrorCode.INVALID_INPUT, assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 4, "a".repeat(2001), ClaimStatus.NONE, null))).getErrorCode());

        when(pets.findById(3L)).thenReturn(Optional.of(pet));
        when(products.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(product));
        assertEquals(ErrorCode.INVALID_INPUT, assertThrows(CustomException.class,
                () -> service.createReview(3L, new CreateInsuranceReviewRequest(10L, 4, "x", ClaimStatus.NONE, 5L))).getErrorCode());
    }

    @Test
    void ageBandSnapshotHandlesAllCategories() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        PetType catType = PetType.builder().code("CAT").name("고양이").build();
        PetBreed catBreed = PetBreed.builder().type(catType).name("코리안 숏헤어").build();

        assertEquals(ReviewAgeBand.UNKNOWN, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(maltese).birthDate(null).build(), today));
        assertEquals(ReviewAgeBand.PUPPY, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(maltese).birthDate(today.minusMonths(6)).build(), today));
        assertEquals(ReviewAgeBand.ADULT, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(maltese).birthDate(today.minusYears(3)).build(), today));
        assertEquals(ReviewAgeBand.SENIOR, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(maltese).birthDate(today.minusYears(8)).build(), today));
        assertEquals(ReviewAgeBand.ADULT, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(catBreed).birthDate(today.minusYears(8)).build(), today));
        assertEquals(ReviewAgeBand.SENIOR, InsuranceReviewService.resolveAgeBand(
                Pet.builder().breed(catBreed).birthDate(today.minusYears(10)).build(), today));
    }

    private static InsuranceReviewAPIRepository.ClaimStatusCount claimCount(ClaimStatus status, long count) {
        return new InsuranceReviewAPIRepository.ClaimStatusCount() {
            public ClaimStatus getClaimStatus() { return status; }
            public long getReviewCount() { return count; }
        };
    }

    private static InsuranceReviewAPIRepository.CoveragePaidCount paidCount(Long id, String code, String name, long count) {
        return new InsuranceReviewAPIRepository.CoveragePaidCount() {
            public Long getCoverageItemId() { return id; }
            public String getCoverageCode() { return code; }
            public String getCoverageName() { return name; }
            public long getPaidCount() { return count; }
        };
    }
}
