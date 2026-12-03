package com.mypetlog.mypetlogadmin.global.config;

import com.mypetlog.mypetlogadmin.board.controller.BoardAdminController;
import com.mypetlog.mypetlogadmin.board.service.BoardService;
import com.mypetlog.mypetlogadmin.global.controller.LayOutController;
import com.mypetlog.mypetlogadmin.global.security.CustomAdminUserDetailsService;
import com.mypetlog.mypetlogadmin.global.security.Custom401Handler;
import com.mypetlog.mypetlogadmin.global.security.Custom403Handler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.mypetlogadmin.board.dto.BoardDTO;
import java.util.List;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@WebMvcTest({LayOutController.class, BoardAdminController.class,
        com.mypetlog.mypetlogadmin.member.controller.MemberController.class})
@Import({AdminSecurityConfig.class, Custom401Handler.class, Custom403Handler.class})
class AdminSecurityContractTest {
    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @MockitoBean CustomAdminUserDetailsService accounts;
    @MockitoBean BoardService boards;
    @MockitoBean com.mypetlog.mypetlogadmin.member.service.MemberAdminService members;
    @MockitoBean com.mypetlog.mypetlogadmin.global.audit.AdminAuditService audit;

    @BeforeEach void account() {
        when(accounts.loadUserByUsername("admin@example.invalid")).thenReturn(User
                .withUsername("admin@example.invalid").password(encoder.encode("synthetic-admin-password"))
                .roles("ADMIN").build());
    }

    @Test void loginFormIncludesCsrfToken() throws Exception {
        var result = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        assertPostFormWithToken(result.getResponse().getContentAsString(), "/login");
    }

    @Test void legacyDemoRedirectsToWorkspace() throws Exception {
        mvc.perform(get("/index2").with(user("administrator").roles("ADMIN")))
                .andExpect(redirectedUrl("/"));
    }

    @Test void boardScreensRenderWithNewShellAndPreserveFormContracts() throws Exception {
        var board = BoardDTO.builder().id(2L).title("<script>test</script>")
                .content("Synthetic content").authorNickname("Synthetic author")
                .createdAt(java.time.LocalDateTime.of(2026, 1, 1, 0, 0)).build();
        when(boards.findBoardById(2L)).thenReturn(board);
        when(boards.categories()).thenReturn(List.of());
        when(boards.petTypes()).thenReturn(List.of());
        when(boards.getPopularBoards(7, 5)).thenReturn(List.of(board));
        for (String path : List.of("/admin/board/2", "/admin/board/popular",
                "/admin/board/create", "/admin/board/2/edit")) {
            var result = mvc.perform(get(path).with(user("administrator").roles("ADMIN")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("/css/admin.css")))
                    .andExpect(content().string(not(containsString("<script>test</script>"))))
                    .andReturn();
            if (path.endsWith("create") || path.endsWith("edit")) {
                assertPostFormWithToken(result.getResponse().getContentAsString(), path);
            }
        }
    }

    @Test void memberPageDoesNotPresentSampleAccountsAsRealUsers() throws Exception {
        when(members.list(any(), anyInt())).thenReturn(org.springframework.data.domain.Page.empty());
        mvc.perform(get("/admin/member/list").with(user("administrator").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("조건에 맞는 회원이 없습니다")))
                .andExpect(content().string(containsString("/css/admin.css")))
                .andExpect(content().string(not(containsString("face1.jpg"))));
    }

    @Test void anonymousDashboardRequiresLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test void ordinaryUserCannotOpenAdministrativePages() throws Exception {
        for (String path : new String[]{"/", "/index2", "/member/mem1", "/community/community1",
                "/market/market1", "/shop/shop1", "/insurance/insurance1", "/hospital/hospital1",
                "/location/location1", "/stat/stat1", "/setting/setting1", "/admin/board/list"}) {
            mvc.perform(get(path).with(user("ordinary").roles("USER"))).andExpect(status().isForbidden());
        }
        verifyNoInteractions(boards);
    }

    @Test void adminDashboardIncludesPostLogoutAndToken() throws Exception {
        var result = mvc.perform(get("/").with(user("administrator").roles("ADMIN")))
                .andExpect(status().isOk()).andReturn();
        assertPostFormWithToken(result.getResponse().getContentAsString(), "/logout");
    }

    @Test void renderedBoardDeleteFormIncludesCsrfToken() throws Exception {
        var board = BoardDTO.builder().id(2L).title("Synthetic board")
                .authorNickname("Synthetic author").createdAt(java.time.LocalDateTime.of(2026, 1, 1, 0, 0)).build();
        when(boards.findBoardAll(any(com.mypetlog.common.core.dto.SearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(board), 0, 10, 1, "Synthetic page"));
        var result = mvc.perform(get("/admin/board/list").with(user("administrator").roles("ADMIN")))
                .andExpect(status().isOk()).andReturn();
        assertPostFormWithToken(result.getResponse().getContentAsString(), "/admin/board/2/delete");
    }

    @Test void jsonAccessDeniedRemainsForbiddenResponse() throws Exception {
        mvc.perform(get("/").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .with(user("ordinary").roles("USER"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("권한이 없습니다."));
    }

    private static void assertPostFormWithToken(String html, String action) {
        var form = Pattern.compile("<form\\b(?=[^>]*\\baction=\"" + Pattern.quote(action)
                + "\")(?=[^>]*\\bmethod=\"post\")[^>]*>(.*?)</form>",
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
        assertTrue(form.find(), "Expected rendered POST form");
        assertTrue(Pattern.compile("<input\\b(?=[^>]*\\bname=\"_csrf\")(?=[^>]*\\bvalue=\"[^\"]+\")[^>]*>")
                .matcher(form.group(1)).find(), "Expected a nonempty CSRF token inside the form");
    }

    @Test void ordinaryUserCannotMutateEvenWithValidCsrf() throws Exception {
        mvc.perform(post("/admin/board/2/delete").param("currentUserId", "1")
                .with(user("ordinary").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(boards);
    }

    @Test void adminMutationRequiresValidCsrf() throws Exception {
        mvc.perform(post("/admin/board/2/delete").param("currentUserId", "1")
                .with(user("administrator").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/board/2/delete").param("currentUserId", "1")
                .with(user("administrator").roles("ADMIN")).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(boards);
    }

    @Test void validAdminMutationReachesController() throws Exception {
        mvc.perform(post("/admin/board/2/delete").param("currentUserId", "1")
                .with(user("administrator").roles("ADMIN")).with(csrf()))
                .andExpect(redirectedUrl("/admin/board/list"));
        verify(boards).deleteBoard(2L);
    }

    @Test void loginRequiresCsrfBeforeAuthentication() throws Exception {
        clearInvocations(accounts);
        mvc.perform(post("/login").param("username", "admin@example.invalid")
                .param("password", "synthetic-admin-password")).andExpect(status().isForbidden());
        verifyNoInteractions(accounts);
    }

    @Test void loginWithTokenAuthenticatesAdmin() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "admin@example.invalid")
                .param("password", "synthetic-admin-password"))
                .andExpect(redirectedUrl("/")).andExpect(authenticated().withRoles("ADMIN"));
    }

    @Test void wrongPasswordDoesNotAuthenticate() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "admin@example.invalid")
                .param("password", "wrong-synthetic-password"))
                .andExpect(redirectedUrl("/login?error=true")).andExpect(unauthenticated());
    }

    @Test void logoutRequiresTokenAndInvalidatesAuthenticatedSession() throws Exception {
        var login = mvc.perform(post("/login").with(csrf()).param("username", "admin@example.invalid")
                .param("password", "synthetic-admin-password")).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get("/logout").session(session)).andExpect(authenticated());
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/login?logout=true")).andExpect(unauthenticated());
        org.junit.jupiter.api.Assertions.assertTrue(session.isInvalid());
    }
}
