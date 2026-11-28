package com.mypetlog.mypetlogapi.insurance;

import com.mypetlog.entity.pet.*;
import com.mypetlog.entity.user.*;
import com.mypetlog.mypetlogapi.pet.service.PetProfileFileService;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full-stack check on the dedicated, disposable local DB (schema built by the Flyway migrations, apps in validate mode):
 * real JWT login, ownership, rule engine with the v2 rule set from migrations V3 and V6, and the stored history.
 * All fixtures are synthetic, uniquely named and removed afterwards.
 */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=validate"})
@ExtendWith(OutputCaptureExtension.class)
class LocalInsuranceRecommendationIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Insurance recommendation tests require the dedicated local DB");
    }

    @Autowired TestRestTemplate http;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired UserAPIRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository links;
    @Autowired AuthTokenAPIRepository tokens;
    @Autowired PasswordEncoder encoder;
    @Autowired PetAPIRepository pets;
    @Autowired PetTypeAPIRepository types;
    @Autowired PetBreedAPIRepository breeds;
    @MockitoBean PetProfileFileService files;

    private Users actor, other;
    private Role role;
    private PetType dogType;
    private PetBreed breed;
    private Pet ownPet, otherPet;
    private String password, access, suffix;
    private final List<String> sensitive = new ArrayList<>();
    private final List<Long> productIds = new ArrayList<>();
    private long fullCover, partialCover, stale, draft, inactive, catOnly;

    @BeforeEach
    void fixture() throws Exception {
        suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        password = "Ins-test!" + suffix;
        role = roles.saveAndFlush(Role.builder().code("INS_IT_" + suffix).name("Synthetic insurance role").build());
        actor = user("ins-" + suffix + "@example.invalid");
        other = user("ins-other-" + suffix + "@example.invalid");
        dogType = types.saveAndFlush(PetType.builder().code("DOG").name("Synthetic dog " + suffix).build());
        breed = breeds.saveAndFlush(PetBreed.builder().type(dogType).name("Synthetic breed " + suffix).sizeGroup("SMALL").build());
        db.update("INSERT INTO breed_risk_tags (breed_id, risk_tag, coverage_item_id, importance, created_at, updated_at) "
                + "SELECT ?, 'synthetic-patella', id, 'HIGH', NOW(6), NOW(6) FROM coverage_items WHERE code = 'PATELLA'", breed.getId());
        // A 3-year-old dog: adult, no senior or puppy rules.
        ownPet = pet(actor);
        otherPet = pet(other);

        String recent = LocalDate.now().minusDays(10).toString();
        fullCover = product("full", "DOG", "PUBLISHED", true, 1, 120, 100, 0, 0, recent, "PATELLA", "ACCIDENT", "SURGERY", "HOSPITALIZATION");
        partialCover = product("partial", "BOTH", "PUBLISHED", true, 0, 240, 50, 80000, 60, recent, "SURGERY");
        stale = product("stale", "DOG", "PUBLISHED", true, null, null, 70, 20000, 14, LocalDate.now().minusDays(400).toString(), "PATELLA");
        draft = product("draft", "DOG", "DRAFT", true, null, null, 100, 0, 0, recent, "PATELLA", "ACCIDENT", "SURGERY", "HOSPITALIZATION");
        inactive = product("inactive", "DOG", "PUBLISHED", false, null, null, 100, 0, 0, recent, "PATELLA");
        catOnly = product("cat", "CAT", "PUBLISHED", true, null, null, 100, 0, 0, recent, "PATELLA", "ACCIDENT", "SURGERY", "HOSPITALIZATION");

        var login = req(HttpMethod.POST, "/api/auth/login", Map.of("username", actor.getEmail(), "password", password), false);
        assertEquals(200, login.getStatusCode().value());
        access = json.readTree(login.getBody()).path("data").path("accessToken").asText();
        assertFalse(access.isBlank());
        sensitive.add(access);
    }

    private Users user(String email) {
        var user = users.saveAndFlush(Users.builder().email(email).nickname("ins-test").passwordHash(encoder.encode(password))
                .enabled(true).locked(false).build());
        links.saveAndFlush(UserRole.builder().users(user).role(role).build());
        return user;
    }

    private Pet pet(Users owner) {
        return pets.saveAndFlush(Pet.builder().owner(owner).breed(breed).name("Synthetic insured pet").gender("MALE")
                .birthDate(LocalDate.now().minusYears(3)).build());
    }

    private long product(String label, String species, String review, boolean active, Integer minAge, Integer maxAge,
                         int rate, int deductible, int waiting, String checked, String... codes) {
        db.update("INSERT INTO insurance_products (name, provider_name, plan_code, active, created_at, updated_at) VALUES (?, 'Synthetic insurer', ?, ?, NOW(6), NOW(6))",
                "Synthetic " + label + " " + suffix, "INS-IT-" + label + "-" + suffix, active);
        long id = db.queryForObject("SELECT id FROM insurance_products WHERE plan_code = ?", Long.class, "INS-IT-" + label + "-" + suffix);
        productIds.add(id);
        db.update("INSERT INTO insurance_product_terms (product_id, target_species, min_join_age_months, max_join_age_months, "
                        + "monthly_premium_from_amount, monthly_premium_from_currency, coverage_rate_percent, deductible_amount, deductible_currency, "
                        + "waiting_period_days, source_url, source_checked_at, review_status, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, 32000, 'KRW', ?, ?, 'KRW', ?, 'https://example.invalid/synthetic', ?, ?, NOW(6), NOW(6))",
                id, species, minAge, maxAge, rate, deductible, waiting, checked, review);
        for (String code : codes) {
            db.update("INSERT INTO insurance_product_coverages (product_id, coverage_item_id, created_at, updated_at) "
                    + "SELECT ?, id, NOW(6), NOW(6) FROM coverage_items WHERE code = ?", id, code);
        }
        return id;
    }

    @AfterEach
    void cleanup(CapturedOutput output) {
        try {
            assertFalse(output.getAll().contains(password), "Password leaked");
            for (String value : sensitive) assertFalse(output.getAll().contains(value), "Token leaked");
        } finally {
            for (Pet p : Arrays.asList(ownPet, otherPet)) if (p != null) db.update("DELETE FROM pet_insurance_matches WHERE pet_id = ?", p.getId());
            for (Long id : productIds) {
                db.update("DELETE FROM insurance_product_coverages WHERE product_id = ?", id);
                db.update("DELETE FROM insurance_product_terms WHERE product_id = ?", id);
                db.update("DELETE FROM insurance_products WHERE id = ?", id);
            }
            if (breed != null) db.update("DELETE FROM breed_risk_tags WHERE breed_id = ?", breed.getId());
            for (Users user : Arrays.asList(actor, other)) if (user != null) {
                db.update("DELETE FROM pets WHERE owner_id = ?", user.getId());
                tokens.deleteAll(tokens.findAllByUsers(user));
                links.deleteAll(links.findByUsersId(user.getId()));
                users.deleteById(user.getId());
            }
            if (breed != null) breeds.deleteById(breed.getId());
            if (dogType != null) types.deleteById(dogType.getId());
            if (role != null) roles.deleteById(role.getId());
        }
    }

    private ResponseEntity<String> req(HttpMethod method, String path, Object body, boolean authenticated) {
        var headers = new HttpHeaders();
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (authenticated) headers.setBearerAuth(access);
        return http.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    private String path(long petId) { return "/api/user/pets/" + petId + "/insurance-recommendations"; }

    private JsonNode product(JsonNode data, long id) {
        for (JsonNode p : data.path("products")) if (p.path("productId").asLong() == id) return p;
        return null;
    }

    @Test
    void ownerGetsRuleBasedRecommendationInTheContractShape() throws Exception {
        var res = req(HttpMethod.GET, path(ownPet.getId()), null, true);
        assertEquals(200, res.getStatusCode().value());
        JsonNode body = json.readTree(res.getBody());
        assertTrue(body.path("success").asBoolean());
        JsonNode data = body.path("data");
        assertEquals(ownPet.getId().longValue(), data.path("petId").asLong());
        assertEquals("v2", data.path("ruleVersion").asText());
        assertTrue(data.path("generatedAt").asText().matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}"), data.path("generatedAt").asText());
        assertEquals("본 정보는 공시 자료 기반 참고용이며 보험 가입 권유가 아닙니다.", data.path("disclaimer").asText());
        assertEquals("FALLBACK", data.path("explanation").path("source").asText());
        assertFalse(data.path("explanation").path("text").asText().isBlank());

        JsonNode firstNeed = data.path("coverageNeeds").get(0);
        assertEquals("PATELLA", firstNeed.path("code").asText());
        assertEquals("슬개골 탈구", firstNeed.path("name").asText());
        assertEquals("HIGH", firstNeed.path("importance").asText());
        assertEquals("품종 위험 태그: synthetic-patella", firstNeed.path("reason").asText());

        JsonNode full = product(data, fullCover);
        JsonNode partial = product(data, partialCover);
        JsonNode old = product(data, stale);
        assertNotNull(full);
        assertNotNull(partial);
        assertNotNull(old);
        assertEquals(100, full.path("score").asInt());
        assertTrue(full.path("score").asInt() > partial.path("score").asInt());
        assertEquals(32000, full.path("monthlyPremiumFrom").path("amount").asInt());
        assertEquals("KRW", full.path("monthlyPremiumFrom").path("currency").asText());
        assertEquals(100, full.path("coverageRatePercent").asInt());
        assertEquals("https://example.invalid/synthetic", full.path("sourceUrl").asText());
        assertTrue(full.path("sourceCheckedAt").asText().matches("\\d{4}-\\d{2}-\\d{2}"));
        assertEquals(List.of("ACCIDENT", "HOSPITALIZATION", "PATELLA", "SURGERY"),
                json.convertValue(full.path("matchedCoverageCodes"), List.class).stream().sorted().toList());
        assertFalse(full.path("staleSource").asBoolean());
        assertTrue(old.path("staleSource").asBoolean());
        assertEquals(List.of("PATELLA"), json.convertValue(old.path("matchedCoverageCodes"), List.class));
    }

    /** Real V4 reference data end to end: breed row, mapped coverage item, importance and reason in the API response. */
    @Test
    void v4BreedDataDrivesTheNeedsForRealBreeds() throws Exception {
        assertEquals(22, db.queryForObject("SELECT COUNT(DISTINCT breed_id) FROM breed_risk_tags WHERE source_url LIKE 'http%'", Integer.class));
        assertEquals(65, db.queryForObject("SELECT COUNT(*) FROM breed_risk_tags WHERE source_url LIKE 'http%'", Integer.class));
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM coverage_items WHERE code = 'SPINE'", Integer.class));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM breed_risk_tags WHERE source_note LIKE '%근거 미확인%'", Integer.class));

        assertEquals("SPINE:HIGH", topNeed("닥스훈트"));
        assertEquals("RESPIRATORY:HIGH", needOf("프렌치 불독", "RESPIRATORY"));
        assertEquals("URINARY:HIGH", needOf("페르시안", "URINARY"));
        assertEquals("HEART:HIGH", needOf("브리티시 숏헤어", "HEART"));
        assertEquals("JOINT:HIGH", needOf("골든 리트리버", "JOINT"));
    }

    private JsonNode needsFor(String breedName) throws Exception {
        Long breedId = db.queryForObject("SELECT id FROM pet_breeds WHERE name = ? AND deleted_at IS NULL", Long.class, breedName);
        Pet realBreedPet = pets.saveAndFlush(Pet.builder().owner(actor).breed(breeds.findById(breedId).orElseThrow()).name("Synthetic v4 pet")
                .gender("MALE").birthDate(LocalDate.now().minusYears(3)).build());
        var res = req(HttpMethod.GET, path(realBreedPet.getId()), null, true);
        assertEquals(200, res.getStatusCode().value());
        db.update("DELETE FROM pet_insurance_matches WHERE pet_id = ?", realBreedPet.getId());
        return json.readTree(res.getBody()).path("data").path("coverageNeeds");
    }

    private String topNeed(String breedName) throws Exception {
        JsonNode first = needsFor(breedName).get(0);
        return first.path("code").asText() + ":" + first.path("importance").asText();
    }

    private String needOf(String breedName, String code) throws Exception {
        for (JsonNode n : needsFor(breedName)) if (n.path("code").asText().equals(code)) return code + ":" + n.path("importance").asText();
        return "missing";
    }

    @Test
    void onlyPublishedActiveProductsOfTheRightSpeciesAreShown() throws Exception {
        JsonNode data = json.readTree(req(HttpMethod.GET, path(ownPet.getId()), null, true).getBody()).path("data");
        assertNull(product(data, draft), "DRAFT terms must not reach customers");
        assertNull(product(data, inactive), "inactive products must not be recommended");
        assertNull(product(data, catOnly), "a cat-only product must not be recommended for a dog");
    }

    @Test
    void sameInputGivesSameProductsAndStoresHistoryOncePerDay() throws Exception {
        JsonNode first = json.readTree(req(HttpMethod.GET, path(ownPet.getId()), null, true).getBody()).path("data");
        JsonNode second = json.readTree(req(HttpMethod.GET, path(ownPet.getId()), null, true).getBody()).path("data");
        assertEquals(first.path("products"), second.path("products"));
        assertEquals(first.path("coverageNeeds"), second.path("coverageNeeds"));

        int mine = 0;
        for (JsonNode p : first.path("products")) if (productIds.contains(p.path("productId").asLong())) mine++;
        assertTrue(mine >= 3);
        List<Map<String, Object>> rows = db.queryForList("SELECT product_id, score, rule_version, explanation_source, status, "
                + "explanation, input_snapshot FROM pet_insurance_matches WHERE pet_id = ? AND product_id IN ("
                + String.join(",", Collections.nCopies(productIds.size(), "?")) + ")",
                concat(ownPet.getId(), productIds));
        assertEquals(mine, rows.size(), "one history row per shown product, not one per request");
        for (Map<String, Object> row : rows) {
            assertEquals("v2", row.get("rule_version"));
            assertEquals("FALLBACK", row.get("explanation_source"));
            assertEquals("SHOWN", row.get("status"));
            assertNotNull(row.get("score"));
            assertFalse(((String) row.get("explanation")).isBlank());
            String snapshot = (String) row.get("input_snapshot");
            assertTrue(snapshot.contains("synthetic-patella"));
            assertFalse(snapshot.contains("Synthetic insured pet"), "the snapshot must not contain the pet name");
            assertFalse(snapshot.contains(actor.getEmail()));
        }
    }

    @Test
    void anonymousForeignAndMissingPetsUseTheExistingStatusRules() {
        assertEquals(401, req(HttpMethod.GET, path(ownPet.getId()), null, false).getStatusCode().value());
        assertEquals(403, req(HttpMethod.GET, path(otherPet.getId()), null, true).getStatusCode().value());
        assertEquals(404, req(HttpMethod.GET, path(Long.MAX_VALUE), null, true).getStatusCode().value());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM pet_insurance_matches WHERE pet_id = ?", Integer.class, otherPet.getId()));
    }

    private static Object[] concat(Long petId, List<Long> ids) {
        List<Object> all = new ArrayList<>();
        all.add(petId);
        all.addAll(ids);
        return all.toArray();
    }
}
