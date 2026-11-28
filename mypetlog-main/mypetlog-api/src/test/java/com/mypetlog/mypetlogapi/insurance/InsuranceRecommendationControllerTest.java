package com.mypetlog.mypetlogapi.insurance;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.insurance.controller.InsuranceExceptionHandler;
import com.mypetlog.mypetlogapi.insurance.controller.InsuranceRecommendationController;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO.*;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceRecommendationService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real controller and advice without a database or security filter chain; ownership and service are mocks. */
class InsuranceRecommendationControllerTest {
    private PetOwnership ownership;
    private InsuranceRecommendationService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ownership = mock(PetOwnership.class);
        service = mock(InsuranceRecommendationService.class);
        mvc = MockMvcBuilders.standaloneSetup(new InsuranceRecommendationController(service, ownership))
                .setControllerAdvice(new InsuranceExceptionHandler()).build();
    }

    private static InsuranceRecommendationDTO sample() {
        return new InsuranceRecommendationDTO(1L, "v1", LocalDateTime.of(2026, 11, 28, 10, 0, 0),
                InsuranceRecommendationService.DISCLAIMER,
                List.of(new CoverageNeedDTO("PATELLA", "슬개골 탈구", "HIGH", "품종 위험 태그: 슬개골", "BREED")),
                List.of(new ProductRecommendationDTO(10L, "가상 펫보험 A", "가상보험사", 82, List.of("PATELLA"),
                        MoneyDTO.of(new BigDecimal("32000.0000"), "KRW"), 70, "https://example.invalid/a",
                        LocalDate.of(2026, 11, 1), false)),
                new ExplanationDTO("설명", "FALLBACK"), InsuranceRecommendationDTO.HealthHistoryDTO.none(false));
    }

    @Test
    void ownerGetsTheContractShape() throws Exception {
        when(service.recommend(1L, false)).thenReturn(sample());
        mvc.perform(get("/api/user/pets/1/insurance-recommendations"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.petId").value(1))
                .andExpect(jsonPath("$.data.ruleVersion").value("v1"))
                .andExpect(jsonPath("$.data.generatedAt").value("2026-11-28T10:00:00"))
                .andExpect(jsonPath("$.data.disclaimer").value("본 정보는 공시 자료 기반 참고용이며 보험 가입 권유가 아닙니다."))
                .andExpect(jsonPath("$.data.coverageNeeds[0].code").value("PATELLA"))
                .andExpect(jsonPath("$.data.coverageNeeds[0].importance").value("HIGH"))
                .andExpect(jsonPath("$.data.products[0].productId").value(10))
                .andExpect(jsonPath("$.data.products[0].score").value(82))
                .andExpect(jsonPath("$.data.products[0].matchedCoverageCodes[0]").value("PATELLA"))
                .andExpect(jsonPath("$.data.products[0].monthlyPremiumFrom.amount").value(32000))
                .andExpect(jsonPath("$.data.products[0].monthlyPremiumFrom.currency").value("KRW"))
                .andExpect(jsonPath("$.data.products[0].coverageRatePercent").value(70))
                .andExpect(jsonPath("$.data.products[0].sourceCheckedAt").value("2026-11-01"))
                .andExpect(jsonPath("$.data.products[0].staleSource").value(false))
                .andExpect(jsonPath("$.data.explanation.source").value("FALLBACK"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("32000.0000"))));
        verify(ownership).requireOwner(any(), eq(1L));
    }

    @Test
    void useHealthHistoryParamIsPassedToTheServiceAndDefaultsToFalse() throws Exception {
        when(service.recommend(1L, true)).thenReturn(sample());
        mvc.perform(get("/api/user/pets/1/insurance-recommendations").param("useHealthHistory", "true")).andExpect(status().isOk());
        verify(service).recommend(1L, true);
        verify(ownership).requireOwner(any(), eq(1L));
    }

    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"UNAUTHORIZED", "NO_PERMISSION", "PET_NOT_FOUND"})
    void ownershipFailuresKeepTheirStatusAndNeverReachTheService(ErrorCode code) throws Exception {
        doThrow(new CustomException(code)).when(ownership).requireOwner(any(), eq(7L));
        HttpStatus expected = HttpStatus.valueOf(code.getStatus().value());
        mvc.perform(get("/api/user/pets/7/insurance-recommendations"))
                .andExpect(status().is(expected.value()))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist());
        verifyNoInteractions(service);
    }

    @Test
    void foreignPetIsForbiddenWith403() throws Exception {
        doThrow(new CustomException(ErrorCode.NO_PERMISSION)).when(ownership).requireOwner(any(), eq(9L));
        mvc.perform(get("/api/user/pets/9/insurance-recommendations")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void malformedPetIdIsBadRequest() throws Exception {
        mvc.perform(get("/api/user/pets/abc/insurance-recommendations")).andExpect(status().isBadRequest());
        verifyNoInteractions(ownership, service);
    }
}
