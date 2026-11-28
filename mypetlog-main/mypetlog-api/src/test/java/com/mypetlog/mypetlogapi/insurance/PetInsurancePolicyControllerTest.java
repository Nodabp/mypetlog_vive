package com.mypetlog.mypetlogapi.insurance;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.insurance.controller.InsuranceExceptionHandler;
import com.mypetlog.mypetlogapi.insurance.controller.PetInsurancePolicyController;
import com.mypetlog.mypetlogapi.insurance.dto.InsurancePolicyDTO.*;
import com.mypetlog.mypetlogapi.insurance.service.PetInsurancePolicyService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real controller and advice; ownership and service are mocks (same pattern as the recommendation controller test). */
class PetInsurancePolicyControllerTest {
    private static final String BODY = "{\"productName\":\"내 보험\",\"startDate\":\"2026-10-01\",\"coverageCodes\":[\"PATELLA\"]}";
    private PetOwnership ownership;
    private PetInsurancePolicyService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ownership = mock(PetOwnership.class);
        service = mock(PetInsurancePolicyService.class);
        mvc = MockMvcBuilders.standaloneSetup(new PetInsurancePolicyController(service, ownership))
                .setControllerAdvice(new InsuranceExceptionHandler()).build();
    }

    private static PolicyDTO dto() {
        return new PolicyDTO(5L, null, false, "내 보험사", "내 보험", "ACTIVE", LocalDate.of(2026, 10, 1), null,
                List.of(new CoverageRefDTO("PATELLA", "슬개골 탈구")), null, true, false);
    }

    @Test
    void ownerListsCreatesUpdatesAndEnds() throws Exception {
        when(service.list(1L)).thenReturn(new PolicyListDTO(List.of(dto()), List.of(), List.of()));
        when(service.create(eq(1L), any())).thenReturn(dto());
        when(service.update(eq(1L), eq(5L), any())).thenReturn(dto());
        when(service.end(1L, 5L)).thenReturn(dto());

        mvc.perform(get("/api/user/pets/1/insurance-policies")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policies[0].productName").value("내 보험"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        mvc.perform(post("/api/user/pets/1/insurance-policies").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.waitingUnknown").value(true));
        mvc.perform(put("/api/user/pets/1/insurance-policies/5").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(post("/api/user/pets/1/insurance-policies/5/end")).andExpect(status().isOk());
        verify(ownership, times(4)).requireOwner(any(), eq(1L));
    }

    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"UNAUTHORIZED", "NO_PERMISSION", "PET_NOT_FOUND"})
    void nonOwnerIsRejectedOnEveryEndpointAndNeverReachesTheService(ErrorCode code) throws Exception {
        doThrow(new CustomException(code)).when(ownership).requireOwner(any(), eq(9L));
        int expected = code.getStatus().value();
        mvc.perform(get("/api/user/pets/9/insurance-policies")).andExpect(status().is(expected));
        mvc.perform(post("/api/user/pets/9/insurance-policies").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().is(expected));
        mvc.perform(put("/api/user/pets/9/insurance-policies/5").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().is(expected));
        mvc.perform(post("/api/user/pets/9/insurance-policies/5/end")).andExpect(status().is(expected))
                .andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(service);
    }

    @Test
    void missingStartDateAndOversizedNamesAreBadRequests() throws Exception {
        mvc.perform(post("/api/user/pets/1/insurance-policies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"내 보험\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/user/pets/1/insurance-policies").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"" + "가".repeat(101) + "\",\"startDate\":\"2026-10-01\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void policyConflictAndNotFoundKeepTheirStatus() throws Exception {
        when(service.end(1L, 5L)).thenThrow(new CustomException(ErrorCode.INSURANCE_POLICY_STATE_CONFLICT));
        when(service.end(1L, 6L)).thenThrow(new CustomException(ErrorCode.INSURANCE_POLICY_NOT_FOUND));
        mvc.perform(post("/api/user/pets/1/insurance-policies/5/end")).andExpect(status().isConflict());
        mvc.perform(post("/api/user/pets/1/insurance-policies/6/end")).andExpect(status().isNotFound());
    }
}
