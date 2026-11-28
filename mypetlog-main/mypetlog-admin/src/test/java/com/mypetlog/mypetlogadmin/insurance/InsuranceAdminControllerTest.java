package com.mypetlog.mypetlogadmin.insurance;

import com.mypetlog.entity.insurance.ReviewStatus;
import com.mypetlog.entity.insurance.TargetSpecies;
import com.mypetlog.mypetlogadmin.global.config.AdminSecurityConfig;
import com.mypetlog.mypetlogadmin.global.controller.LayOutController;
import com.mypetlog.mypetlogadmin.global.security.Custom401Handler;
import com.mypetlog.mypetlogadmin.global.security.Custom403Handler;
import com.mypetlog.mypetlogadmin.global.security.CustomAdminUserDetailsService;
import com.mypetlog.mypetlogadmin.insurance.controller.InsuranceAdminController;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductDetail;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductForm;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductRow;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceProductAdminService;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceStateException;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({LayOutController.class, InsuranceAdminController.class})
@Import({AdminSecurityConfig.class, Custom401Handler.class, Custom403Handler.class})
class InsuranceAdminControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CustomAdminUserDetailsService accounts;
    @MockitoBean InsuranceProductAdminService service;

    @BeforeEach
    void stub() {
        var row = new InsuranceProductRow(5L, "<b>가상 플랜</b>", "가상손해보험", ReviewStatus.DRAFT, true,
                TargetSpecies.DOG, LocalDate.of(2026, 1, 1), 300, true);
        when(service.list(any(), anyInt())).thenReturn(new PageImpl<>(List.of(row)));
        var form = new InsuranceProductForm();
        form.setName("가상 플랜");
        form.setSourceUrl("https://example.invalid/a");
        form.setSourceCheckedAt(LocalDate.of(2026, 11, 1));
        form.setTargetSpecies(TargetSpecies.DOG);
        form.setProviderName("가상손해보험");
        when(service.blankForm()).thenReturn(new InsuranceProductForm());
        when(service.detail(5L)).thenReturn(new InsuranceProductDetail(5L, form, ReviewStatus.DRAFT, 27, false, false, List.of()));
        when(service.withCatalog(any())).thenAnswer(a -> a.getArgument(0));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return user("administrator").roles("ADMIN");
    }

    @Test
    void anonymousIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/admin/insurance/list")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/admin/insurance/5/approve").with(csrf())).andExpect(status().is3xxRedirection());
        verifyNoInteractions(service);
    }

    @Test
    void ordinaryUserIsForbiddenEverywhere() throws Exception {
        var u = user("ordinary").roles("USER");
        mvc.perform(get("/admin/insurance/list").with(u)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/insurance/create").with(u)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/insurance/5").with(u)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/insurance/create").with(u).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/insurance/5/approve").with(u).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/insurance/5/archive").with(u).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void mutationsRequireCsrf() throws Exception {
        mvc.perform(post("/admin/insurance/5/approve").with(admin())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/insurance/create").with(admin())).andExpect(status().isForbidden());
        verify(service, never()).approve(any());
    }

    @Test
    void listEscapesTextShowsStaleAndNotice() throws Exception {
        mvc.perform(get("/admin/insurance/list").param("status", "DRAFT").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;b&gt;가상 플랜&lt;/b&gt;")))
                .andExpect(content().string(containsString("갱신 필요")))
                .andExpect(content().string(containsString("PUBLISHED")));
        verify(service).list(eq(ReviewStatus.DRAFT), eq(0));
    }

    @Test
    void viewShowsApproveFormWithCsrfToken() throws Exception {
        var body = mvc.perform(get("/admin/insurance/5").with(admin())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("/admin/insurance/5/approve"));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("name=\"_csrf\""));
    }

    @Test
    void createInvalidReturns400WithFieldMessage() throws Exception {
        when(service.create(any())).thenThrow(new InsuranceValidationException(
                List.of(new InsuranceValidationException.Issue("sourceUrl", "출처 URL을 입력해 주세요."))));
        mvc.perform(post("/admin/insurance/create").with(admin()).with(csrf()).param("name", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("출처 URL을 입력해 주세요.")));
    }

    @Test
    void createSuccessRedirectsToDetail() throws Exception {
        when(service.create(any())).thenReturn(new InsuranceProductAdminService.SaveResult(9L, List.of()));
        mvc.perform(post("/admin/insurance/create").with(admin()).with(csrf()).param("name", "x"))
                .andExpect(redirectedUrl("/admin/insurance/9"));
    }

    @Test
    void typeMismatchIsReportedWithoutCallingService() throws Exception {
        mvc.perform(post("/admin/insurance/create").with(admin()).with(csrf()).param("minJoinAgeMonths", "abc"))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any());
    }

    @Test
    void identityAndStatusFieldsAreNotBindable() throws Exception {
        when(service.create(any())).thenReturn(new InsuranceProductAdminService.SaveResult(9L, List.of()));
        mvc.perform(post("/admin/insurance/create").with(admin()).with(csrf())
                .param("name", "x").param("reviewStatus", "PUBLISHED").param("id", "3"));
        var captor = org.mockito.ArgumentCaptor.forClass(InsuranceProductForm.class);
        verify(service).create(captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals("x", captor.getValue().getName());
    }

    @Test
    void approveFailureShowsMessageAndStateErrorsAreReported() throws Exception {
        doThrow(new InsuranceValidationException(
                List.of(new InsuranceValidationException.Issue("coverages", "보장 항목을 1개 이상 연결해 주세요."))))
                .when(service).approve(5L);
        mvc.perform(post("/admin/insurance/5/approve").with(admin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/insurance/5"))
                .andExpect(flash().attributeExists("errorMessage"));
        doThrow(new InsuranceStateException("공개(PUBLISHED) 상품만 보관할 수 있습니다.")).when(service).archive(5L);
        mvc.perform(post("/admin/insurance/5/archive").with(admin()).with(csrf()))
                .andExpect(flash().attribute("errorMessage", "공개(PUBLISHED) 상품만 보관할 수 있습니다."));
    }

    @Test
    void approveAndArchiveSucceed() throws Exception {
        mvc.perform(post("/admin/insurance/5/approve").with(admin()).with(csrf()))
                .andExpect(flash().attributeExists("successMessage"));
        mvc.perform(post("/admin/insurance/5/archive").with(admin()).with(csrf()))
                .andExpect(flash().attributeExists("successMessage"));
        verify(service).approve(5L);
        verify(service).archive(5L);
    }
}
