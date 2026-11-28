package com.mypetlog.mypetlogadmin.insurance;

import com.mypetlog.entity.insurance.ClaimStatus;
import com.mypetlog.entity.insurance.ReviewAgeBand;
import com.mypetlog.entity.insurance.ReviewVisibility;
import com.mypetlog.mypetlogadmin.global.config.AdminSecurityConfig;
import com.mypetlog.mypetlogadmin.global.controller.LayOutController;
import com.mypetlog.mypetlogadmin.global.security.Custom401Handler;
import com.mypetlog.mypetlogadmin.global.security.Custom403Handler;
import com.mypetlog.mypetlogadmin.global.security.CustomAdminUserDetailsService;
import com.mypetlog.mypetlogadmin.insurance.controller.InsuranceReviewAdminController;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceReviewAdminRow;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceReviewAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({LayOutController.class, InsuranceReviewAdminController.class})
@Import({AdminSecurityConfig.class, Custom401Handler.class, Custom403Handler.class})
class InsuranceReviewAdminControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CustomAdminUserDetailsService accounts;
    @MockitoBean InsuranceReviewAdminService service;

    @BeforeEach
    void stub() {
        var row = new InsuranceReviewAdminRow(
                12L, 5L, "가상 플랜 A", "민지집사", "말티즈", ReviewAgeBand.PUPPY,
                4, ClaimStatus.PAID, "슬개골 탈구", "<script>alert(1)</script>지급 완료",
                ReviewVisibility.VISIBLE, LocalDateTime.of(2026, 11, 28, 10, 0));
        when(service.list(any(), anyInt())).thenReturn(new PageImpl<>(List.of(row)));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return user("administrator").roles("ADMIN");
    }

    @Test
    void anonymousIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/admin/insurance/reviews")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/admin/insurance/reviews/12/toggle-visibility").with(csrf())).andExpect(status().is3xxRedirection());
        verifyNoInteractions(service);
    }

    @Test
    void ordinaryUserIsForbidden() throws Exception {
        var u = user("ordinary").roles("USER");
        mvc.perform(get("/admin/insurance/reviews").with(u)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/insurance/reviews/12/toggle-visibility").with(u).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void toggleRequiresCsrf() throws Exception {
        mvc.perform(post("/admin/insurance/reviews/12/toggle-visibility").with(admin())).andExpect(status().isForbidden());
        verify(service, never()).toggleVisibility(any());
    }

    @Test
    void listEscapesReviewContentAndRendersToggleForm() throws Exception {
        mvc.perform(get("/admin/insurance/reviews").param("visibility", "VISIBLE").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;/script&gt;지급 완료")))
                .andExpect(content().string(containsString("/admin/insurance/reviews/12/toggle-visibility")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        verify(service).list(eq(ReviewVisibility.VISIBLE), eq(0));
    }

    @Test
    void toggleVisibilityRedirectsWithSuccessFlash() throws Exception {
        when(service.toggleVisibility(12L)).thenReturn(ReviewVisibility.HIDDEN);
        mvc.perform(post("/admin/insurance/reviews/12/toggle-visibility")
                        .param("filterVisibility", "VISIBLE")
                        .with(admin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/insurance/reviews?visibility=VISIBLE"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(service).toggleVisibility(12L);
    }
}
