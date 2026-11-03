package com.mypetlog.mypetlogapi.login;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.entity.user.*;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.User;
import org.springframework.http.*;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Opt-in only: real HTTP/security/JPA, synthetic rows, dedicated disposable local MySQL. */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=validate"})
@ExtendWith(OutputCaptureExtension.class)
@AutoConfigureMockMvc(print = org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint.NONE)
class LocalAuthenticationIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL"))) {
            throw new IllegalStateException("Authentication integration tests require the dedicated local database");
        }
    }

    @Autowired TestRestTemplate http;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired UserAPIRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository userRoles;
    @Autowired AuthTokenAPIRepository tokens;
    @Autowired JwtTokenProvider jwt;
    @Autowired MockMvc mvc;

    private Users user;
    private Role role;
    private String password;
    private final List<String> sensitive = new ArrayList<>();

    @BeforeEach
    void createSyntheticFixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        password = "Auth-test!" + suffix;
        role = roles.saveAndFlush(Role.builder().code("AUTH_IT_" + suffix).name("Synthetic auth test role").build());
        user = users.saveAndFlush(Users.builder().email("auth-" + suffix + "@example.invalid")
                .nickname("auth-test").passwordHash(encoder.encode(password)).enabled(true).locked(false).build());
        userRoles.saveAndFlush(UserRole.builder().users(user).role(role).build());
    }

    @AfterEach
    void removeOnlyOwnedFixture(CapturedOutput output) {
        try {
            // Boolean assertions avoid including credentials/tokens in failed assertion messages.
            for (String value : sensitive) assertFalse(output.getAll().contains(value), "Authentication token leaked to log");
            assertFalse(output.getAll().contains(password), "Password leaked to log");
        } finally {
            if (user != null) {
                tokens.deleteAll(tokens.findAllByUsers(user));
                userRoles.deleteAll(userRoles.findByUsersId(user.getId()));
                users.deleteById(user.getId());
            }
            if (role != null) roles.deleteById(role.getId());
        }
    }

    private ResponseEntity<String> request(HttpMethod method, String path, Object body, String access, String refresh) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (access != null) headers.setBearerAuth(access);
        if (refresh != null) headers.add(HttpHeaders.COOKIE, "refreshToken=" + refresh);
        return http.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception { return mapper.readTree(response.getBody()); }

    private record Login(String access, String refresh, String cookie) {}

    private Login login(boolean rememberMe) throws Exception {
        var response = request(HttpMethod.POST, "/api/auth/login",
                Map.of("username", user.getEmail(), "password", password, "rememberMe", rememberMe), null, null);
        assertEquals(200, response.getStatusCode().value(), "Valid login status");
        assertTrue(json(response).path("success").asBoolean(), "Valid login rejected");
        String access = json(response).path("data").path("accessToken").asText();
        assertFalse(access.isBlank(), "Missing access token");
        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie, "Missing refresh cookie");
        String refresh = cookie.substring("refreshToken=".length(), cookie.indexOf(';'));
        sensitive.add(access);
        sensitive.add(refresh);
        return new Login(access, refresh, cookie);
    }

    private void unauthorized(ResponseEntity<String> response) throws Exception {
        assertFalse(json(response).path("success").asBoolean(), "Invalid authentication accepted");
        assertEquals(401, response.getStatusCode().value(), "Authentication failure must return HTTP 401");
    }

    @Test
    void loginRefreshAndLogoutLifecycle() throws Exception {
        Login login = login(false);
        assertTrue(login.cookie.contains("HttpOnly") && login.cookie.contains("SameSite=Lax")
                && login.cookie.contains("Path=/"), "Refresh cookie attributes");
        assertFalse(login.cookie.contains("Secure"), "Local HTTP cookie compatibility");
        assertTrue(jwt.validate(login.access), "Issued access signature");
        var accessClaims = jwt.getClaims(login.access);
        assertEquals(Duration.ofMinutes(15), Duration.between(accessClaims.getIssuedAt().toInstant(), accessClaims.getExpiration().toInstant()));
        var me = request(HttpMethod.GET, "/api/auth/me", null, login.access, null);
        assertEquals(200, me.getStatusCode().value());
        assertTrue(user.getEmail().equals(json(me).path("data").path("user").path("email").asText()), "User identity mismatch");
        var refreshed = request(HttpMethod.POST, "/api/auth/refresh", null, null, login.refresh);
        assertTrue(json(refreshed).path("success").asBoolean(), "Refresh failed");
        String nextAccess = json(refreshed).path("data").path("accessToken").asText();
        sensitive.add(nextAccess);
        assertTrue(jwt.validate(nextAccess), "Refreshed access signature");
        var logout = request(HttpMethod.POST, "/api/auth/logout", null, nextAccess, login.refresh);
        assertTrue(json(logout).path("success").asBoolean(), "Logout failed");
        assertTrue(tokens.findAllByUsers(user).stream().allMatch(t -> Boolean.TRUE.equals(t.getRevoked())), "Logout must revoke stored tokens");
        var cookies = logout.getHeaders().get(HttpHeaders.SET_COOKIE);
        assertNotNull(cookies);
        assertTrue(cookies.stream().anyMatch(c -> c.startsWith("refreshToken=") && c.contains("Max-Age=0")), "Refresh cookie not cleared");
    }

    @Test
    void rememberMeKeepsExistingLifetime() throws Exception {
        Login login = login(true);
        var claims = jwt.getClaims(login.access);
        assertEquals(Duration.ofMinutes(30), Duration.between(claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()));
        var stored = tokens.findByUsers(user).orElseThrow();
        assertTrue(stored.getRefreshTokenExpiry().isAfter(LocalDateTime.now().plusDays(29)), "Remember-me expiry");
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        unauthorized(request(HttpMethod.POST, "/api/auth/login", Map.of("username", user.getEmail(), "password", "incorrect-test-password"), null, null));
        assertTrue(tokens.findAllByUsers(user).isEmpty(), "Failed login must not issue tokens");
    }

    @Test
    void missingAccountIsUnauthorized() throws Exception {
        unauthorized(request(HttpMethod.POST, "/api/auth/login", Map.of("username", "missing-" + UUID.randomUUID() + "@example.invalid", "password", password), null, null));
    }

    @Test
    void lockedAccountIsUnauthorized() throws Exception {
        user.setLocked(true);
        users.saveAndFlush(user);
        unauthorized(request(HttpMethod.POST, "/api/auth/login", Map.of("username", user.getEmail(), "password", password), null, null));
    }

    @Test
    void disabledAccountIsUnauthorized() throws Exception {
        user.setEnabled(false);
        users.saveAndFlush(user);
        unauthorized(request(HttpMethod.POST, "/api/auth/login", Map.of("username", user.getEmail(), "password", password), null, null));
    }

    @Test
    void meDoesNotExposePasswordHash() throws Exception {
        Login login = login(false);
        var me = request(HttpMethod.GET, "/api/auth/me", null, login.access, null);
        assertEquals(200, me.getStatusCode().value());
        assertFalse(json(me).path("data").path("user").has("passwordHash"), "Password hash exposed in /me response");
    }

    @Test
    void unauthenticatedMeIsUnauthorized() throws Exception {
        unauthorized(request(HttpMethod.GET, "/api/auth/me", null, null, null));
    }

    @Test
    void missingRefreshIsUnauthorized() throws Exception {
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, null));
    }

    @Test
    void malformedRefreshIsUnauthorized() throws Exception {
        String malformed = "invalid-auth-test-token";
        sensitive.add(malformed);
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, malformed));
    }

    @Test
    void expiredJwtRefreshIsUnauthorized() throws Exception {
        String expired = jwt.createRefreshToken(user.getEmail(), Duration.ofMinutes(-2));
        sensitive.add(expired);
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, expired));
    }

    @Test
    void expiredRefreshIsUnauthorized() throws Exception {
        Login login = login(false);
        var stored = tokens.findByUsers(user).orElseThrow();
        stored.setRefreshTokenExpiry(LocalDateTime.now().minusMinutes(1));
        tokens.saveAndFlush(stored);
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, login.refresh));
    }

    @Test
    void revokedRefreshIsUnauthorized() throws Exception {
        Login login = login(false);
        request(HttpMethod.POST, "/api/auth/logout", null, login.access, login.refresh);
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, login.refresh));
    }

    @Test
    void expiredAccessIsUnauthorizedEvenWithExistingSession() throws Exception {
        login(false);
        String expired = jwt.createAccessToken(user.getEmail(), List.of(role.getCode()), Duration.ofMinutes(-2));
        sensitive.add(expired);
        var principal = User.withUsername(user.getEmail()).password("unused").roles("USER").build();
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("SPRING_SECURITY_CONTEXT", new SecurityContextImpl(authentication));
        var result = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/auth/me").session(session).header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)).andReturn();
        assertEquals(401, result.getResponse().getStatus(), "Expired bearer must not fall back to an authenticated session");
    }

    @Test
    void revokedAccessIsUnauthorized() throws Exception {
        Login login = login(false);
        request(HttpMethod.POST, "/api/auth/logout", null, login.access, login.refresh);
        var response = request(HttpMethod.GET, "/api/auth/me", null, login.access, null);
        assertEquals(401, response.getStatusCode().value(), "Revoked bearer token must return HTTP 401");
    }

    @Test
    void nearExpiryRefreshRotates() throws Exception {
        Login login = login(false);
        var stored = tokens.findByUsers(user).orElseThrow();
        stored.setRefreshTokenExpiry(LocalDateTime.now().plusDays(1));
        tokens.saveAndFlush(stored);
        var response = request(HttpMethod.POST, "/api/auth/refresh", null, null, login.refresh);
        assertTrue(json(response).path("success").asBoolean(), "Rotation failed");
        String nextRefresh = tokens.findByUsers(user).orElseThrow().getRefreshToken();
        sensitive.add(nextRefresh);
        assertFalse(login.refresh.equals(nextRefresh), "Near-expiry refresh did not rotate");
        unauthorized(request(HttpMethod.POST, "/api/auth/refresh", null, null, login.refresh));
    }
}
