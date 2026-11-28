package com.mypetlog.mypetlogadmin.insurance.service;

import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceReviewAdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class InsuranceReviewAdminServiceTest {
    private InsuranceReviewAdminRepository reviews;
    private InsuranceReviewAdminService service;

    @BeforeEach
    void setUp() {
        reviews = mock(InsuranceReviewAdminRepository.class);
        service = new InsuranceReviewAdminService(reviews);
    }

    @Test
    void toggleVisibilityFlipsBetweenVisibleAndHidden() {
        InsuranceReview review = InsuranceReview.builder().visibility(ReviewVisibility.VISIBLE).build();
        review.setId(7L);
        when(reviews.findByIdAndDeletedAtIsNull(7L)).thenReturn(Optional.of(review));

        assertEquals(ReviewVisibility.HIDDEN, service.toggleVisibility(7L));
        assertEquals(ReviewVisibility.HIDDEN, review.getVisibility());

        assertEquals(ReviewVisibility.VISIBLE, service.toggleVisibility(7L));
        assertEquals(ReviewVisibility.VISIBLE, review.getVisibility());
        verify(reviews, times(2)).save(review);
    }

    @Test
    void toggleVisibilityThrows404WhenMissing() {
        when(reviews.findByIdAndDeletedAtIsNull(99L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.toggleVisibility(99L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void listDelegatesByVisibilityFilterAndMapsRow() {
        Users author = Users.builder().nickname("민지집사").build();
        InsuranceProduct product = InsuranceProduct.builder().name("가상 플랜").build();
        product.setId(3L);
        PetBreed breed = PetBreed.builder().name("말티즈").build();
        CoverageItem patella = CoverageItem.builder().code("PATELLA").name("슬개골 탈구").build();
        InsuranceReview review = InsuranceReview.builder()
                .author(author).product(product).breed(breed).ageBand(ReviewAgeBand.ADULT)
                .rating(4).claimStatus(ClaimStatus.PAID).claimCoverageItem(patella)
                .content("참고 후기").visibility(ReviewVisibility.HIDDEN).build();
        review.setId(11L);
        when(reviews.findByDeletedAtIsNullAndVisibility(eq(ReviewVisibility.HIDDEN), any()))
                .thenReturn(new PageImpl<>(List.of(review)));

        var page = service.list(ReviewVisibility.HIDDEN, 0);

        assertThat(page.getContent()).hasSize(1);
        var row = page.getContent().getFirst();
        assertThat(row.id()).isEqualTo(11L);
        assertThat(row.productName()).isEqualTo("가상 플랜");
        assertThat(row.breedName()).isEqualTo("말티즈");
        assertThat(row.claimCoverageName()).isEqualTo("슬개골 탈구");
        assertThat(row.visibility()).isEqualTo(ReviewVisibility.HIDDEN);
    }
}
