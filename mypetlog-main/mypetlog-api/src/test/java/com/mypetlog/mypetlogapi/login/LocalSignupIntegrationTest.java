package com.mypetlog.mypetlogapi.login;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=validate"})
@ExtendWith(OutputCaptureExtension.class)
class LocalSignupIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL"))) {
            throw new IllegalStateException("Signup tests require the dedicated local database");
        }
    }
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    private String email;
    private String password;
    private Long ownedRole;
    private final List<String> tokens = new ArrayList<>();

    @BeforeEach void fixture() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        email = "signup-" + suffix + "@example.invalid";
        password = "Signup-test!" + suffix;
        if (db.queryForObject("SELECT COUNT(*) FROM roles WHERE code='USER'", Integer.class) == 0) {
            db.update("INSERT INTO roles (code,name,created_at,updated_at) VALUES ('USER','Synthetic signup role',NOW(6),NOW(6))");
            ownedRole = db.queryForObject("SELECT id FROM roles WHERE code='USER'", Long.class);
        }
    }

    @AfterEach void cleanup(CapturedOutput output) {
        try {
            assertFalse(output.getAll().contains(password), "Signup password leaked to log");
            for (String token : tokens) assertFalse(output.getAll().contains(token), "Token leaked to log");
        } finally {
            var ids = db.queryForList("SELECT id FROM users WHERE email=?", Long.class, email);
            for (Long id : ids) {
                db.update("DELETE FROM auth_tokens WHERE user_id=?", id);
                db.update("DELETE FROM terms_agreements WHERE user_id=?", id);
                db.update("DELETE FROM user_addresses WHERE user_id=?", id);
                db.update("DELETE FROM user_roles WHERE user_id=?", id);
                db.update("DELETE FROM users WHERE id=?", id);
            }
            if (ownedRole != null) db.update("DELETE FROM roles WHERE id=?", ownedRole);
        }
    }

    private Map<String,Object> payload() {
        Map<String,Object> body = new HashMap<>();
        body.put("email", email); body.put("password", password); body.put("nickname", "signup-test");
        body.put("receiverName", "Synthetic User"); body.put("receiverPhone", "010-0000-0000");
        body.put("birthDate", "2000-01-01"); body.put("gender", "female");
        body.put("termsAgreements", List.of(Map.of("termCode","TERMS001","agreed",true),
                Map.of("termCode","TERMS002","agreed",true), Map.of("termCode","TERMS003","agreed",false)));
        return body;
    }
    private ResponseEntity<String> signup(Object body) {
        return http.postForEntity("/api/signup", body, String.class);
    }
    private void rejected(Map<String,Object> body) throws Exception {
        var response = signup(body);
        assertEquals(400, response.getStatusCode().value());
        assertFalse(mapper.readTree(response.getBody()).path("success").asBoolean());
        assertFalse(response.getBody().contains(password), "Rejected password exposed");
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email));
    }

    @Test void signupThenLoginAndMe() throws Exception {
        var body = payload();
        body.put("address", Map.of("country","대한민국","state","테스트도","city","테스트시",
                "street","합성로 1","detail","검증용","zipCode","00000"));
        body.put("isDefault", true);
        assertEquals(200, signup(body).getStatusCode().value());
        Long id = db.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        assertTrue(encoder.matches(password, db.queryForObject("SELECT password_hash FROM users WHERE id=?", String.class, id)));
        assertEquals(3, db.queryForObject("SELECT COUNT(*) FROM terms_agreements WHERE user_id=?", Integer.class, id));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM terms_agreements WHERE user_id=? AND agreed=1", Integer.class, id));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM user_addresses WHERE user_id=?", Integer.class, id));
        var login = http.postForEntity("/api/auth/login", Map.of("username",email,"password",password), String.class);
        assertEquals(200, login.getStatusCode().value());
        String access = mapper.readTree(login.getBody()).path("data").path("accessToken").asText();
        assertFalse(access.isBlank()); tokens.add(access);
        String cookie = login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull(cookie);
        tokens.add(cookie.substring("refreshToken=".length(), cookie.indexOf(';')));
        HttpHeaders headers = new HttpHeaders(); headers.setBearerAuth(access);
        var me = http.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertEquals(200, me.getStatusCode().value());
        assertTrue(email.equals(mapper.readTree(me.getBody()).path("data").path("user").path("email").asText()));
        assertFalse(mapper.readTree(me.getBody()).path("data").path("user").has("passwordHash"));
    }
    @Test void duplicateEmailIsConflict() throws Exception {
        var body = payload(); signup(body);
        var duplicate = signup(body);
        assertEquals(409, duplicate.getStatusCode().value());
        assertFalse(mapper.readTree(duplicate.getBody()).path("success").asBoolean());
    }
    @Test void blankPasswordIsBadRequest() throws Exception {
        var body=payload(); body.put("password", " "); rejected(body);
    }
    @Test void invalidEmailIsBadRequest() throws Exception {
        var body=payload(); body.put("email", "invalid-email"); rejected(body);
    }
    @Test void missingRequiredAgreementIsBadRequest() throws Exception {
        var body=payload(); body.put("termsAgreements", List.of(Map.of("termCode","TERMS001","agreed",true))); rejected(body);
    }
    @Test void declinedRequiredAgreementIsBadRequest() throws Exception {
        var body=payload(); body.put("termsAgreements", List.of(Map.of("termCode","TERMS001","agreed",true),
                Map.of("termCode","TERMS002","agreed",false))); rejected(body);
    }
    @Test void malformedAgreementShapeIsBadRequest() throws Exception {
        var body=payload(); body.put("termsAgreements", Map.of()); rejected(body);
    }
    @Test void duplicateAgreementIsBadRequest() throws Exception {
        var body=payload(); body.put("termsAgreements", List.of(Map.of("termCode","TERMS001","agreed",true),
                Map.of("termCode","TERMS001","agreed",true),Map.of("termCode","TERMS002","agreed",true))); rejected(body);
    }
}
