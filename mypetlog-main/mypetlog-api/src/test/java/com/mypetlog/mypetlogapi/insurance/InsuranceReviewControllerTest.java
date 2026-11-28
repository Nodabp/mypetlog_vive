package com.mypetlog.mypetlogapi.insurance;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.ClaimStatus;
import com.mypetlog.mypetlogapi.insurance.controller.InsuranceExceptionHandler;
import com.mypetlog.mypetlogapi.insurance.controller.InsuranceReviewController;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceReviewDTO.*;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceReviewService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real review controller and exception handler without a DB or security filter chain. */
class InsuranceReviewControllerTest {
    private PetOwnership ownership;
    private InsuranceReviewService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ownership = mock(PetOwnership.class);
        service = mock(InsuranceReviewService.class);
        mvc = MockMvcBuilders.standaloneSetup(new InsuranceReviewController(service, ownership))
                .setControllerAdvice(new InsuranceExceptionHandler())
                .build();
    }

    @Test
    void listReviewsReturnsSummaryAndItemsWithBreedFilter() throws Exception {
        var summary = new InsuranceReviewSummaryDTO(
                3L,
                4.3,
                Map.of("NONE", 1L, "PAID", 1L, "PARTIAL", 1L, "DENIED", 0L),
                List.of(new CoveragePaidCountDTO(5L, "PATELLA", "슬개골 탈구", 2L)));
        var item = new InsuranceReviewItemDTO(
                101L, 10L, "민지집사", 2L, "말티즈", "ADULT", 5,
                "PAID", 5L, "PATELLA", "슬개골 탈구", "약관 확인에 도움이 되었습니다.",
                LocalDateTime.of(2026, 11, 28, 12, 0, 0));
        var response = new InsuranceReviewListResponseDTO(
                10L, 2L, summary, List.of(item),
                List.of(new CoverageItemOptionDTO(5L, "PATELLA", "슬개골 탈구")),
                0, 10, 3L, 1, false);
        when(service.getProductReviews(10L, 2L, 0, 10)).thenReturn(response);

        mvc.perform(get("/api/insurance/products/10/reviews").param("breedId", "2").param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.productId").value(10))
                .andExpect(jsonPath("$.data.breedId").value(2))
                .andExpect(jsonPath("$.data.summary.totalCount").value(3))
                .andExpect(jsonPath("$.data.summary.averageRating").value(4.3))
                .andExpect(jsonPath("$.data.summary.claimStatusCounts.PAID").value(1))
                .andExpect(jsonPath("$.data.summary.coveragePaidCounts[0].coverageCode").value("PATELLA"))
                .andExpect(jsonPath("$.data.summary.coveragePaidCounts[0].count").value(2))
                .andExpect(jsonPath("$.data.reviews[0].authorNickname").value("민지집사"))
                .andExpect(jsonPath("$.data.reviews[0].breedName").value("말티즈"));
    }

    @Test
    void ownerCreatesReviewAndGets201() throws Exception {
        var created = new InsuranceReviewItemDTO(
                201L, 10L, "민지집사", 2L, "말티즈", "PUPPY", 4,
                "PAID", 5L, "PATELLA", "슬개골 탈구", "지급 절차를 참고했습니다.",
                LocalDateTime.of(2026, 11, 28, 12, 30, 0));
        when(service.createReview(eq(1L), any())).thenReturn(created);

        String body = """
                {"productId":10,"rating":4,"claimStatus":"PAID","claimCoverageItemId":5,"content":"지급 절차를 참고했습니다."}
                """;
        mvc.perform(post("/api/user/pets/1/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.reviewId").value(201))
                .andExpect(jsonPath("$.data.rating").value(4))
                .andExpect(jsonPath("$.data.claimStatus").value("PAID"));
        verify(ownership).requireOwner(any(), eq(1L));
        verify(service).createReview(eq(1L), eq(new CreateInsuranceReviewRequest(10L, 4, "지급 절차를 참고했습니다.", ClaimStatus.PAID, 5L)));
    }

    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"UNAUTHORIZED", "NO_PERMISSION", "PET_NOT_FOUND"})
    void nonOwnerOrUnauthenticatedCreateIsRejectedBeforeService(ErrorCode code) throws Exception {
        doThrow(new CustomException(code)).when(ownership).requireOwner(any(), eq(7L));
        String body = """
                {"productId":10,"rating":5,"claimStatus":"NONE","content":"테스트"}
                """;
        mvc.perform(post("/api/user/pets/7/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is(HttpStatus.valueOf(code.getStatus().value()).value()))
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    @Test
    void duplicateReviewReturns409Conflict() throws Exception {
        when(service.createReview(eq(1L), any())).thenThrow(new CustomException(ErrorCode.DUPLICATE_REVIEW));
        String body = """
                {"productId":10,"rating":4,"claimStatus":"NONE","content":"중복 후기"}
                """;
        mvc.perform(post("/api/user/pets/1/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void invalidRatingOrTooLongContentReturns400WithoutCallingService() throws Exception {
        mvc.perform(post("/api/user/pets/1/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":10,"rating":0,"content":"별점 범위 초과"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/user/pets/1/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":10,"rating":6,"content":"별점 범위 초과"}
                                """))
                .andExpect(status().isBadRequest());

        String overLimit = "가".repeat(2001);
        mvc.perform(post("/api/user/pets/1/insurance-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":10,\"rating\":5,\"content\":\"" + overLimit + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
