package com.mypetlog.mypetlogapi.insurance;

import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.Role;
import com.mypetlog.entity.user.UserRole;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.pet.service.PetProfileFileService;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.RoleRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserRoleRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetBreedAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetTypeAPIRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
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
 * Full-stack integration test against the disposable local MySQL DB (with Flyway V7 migration + Hibernate validate):
 * verifies breed filter, aggregates, non-owner rejection, duplicate rejection, and hidden review exclusion.
 */
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "spring.jpa.hibernate.ddl-auto=validate"})
class LocalInsuranceReviewIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Insurance review integration tests require the dedicated local DB");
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

    private Users userA, userB, userC;
    private Role role;
    private PetType dogType;
    private PetBreed breedOne, breedTwo;
    private Pet petA, petB, petC;
    private long productId, patellaId, dentalId;
    private String password, tokenA, tokenB, tokenC;

    @BeforeEach
    void fixture() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        password = "Rev-test!" + suffix;
        role = roles.saveAndFlush(Role.builder().code("REV_IT_" + suffix).name("Synthetic review role").build());
        userA = createUser("rev-a-" + suffix + "@example.invalid", "작성자A");
        userB = createUser("rev-b-" + suffix + "@example.invalid", "작성자B");
        userC = createUser("rev-c-" + suffix + "@example.invalid", "작성자C");

        dogType = types.saveAndFlush(PetType.builder().code("DOG").name("Synthetic dog " + suffix).build());
        breedOne = breeds.saveAndFlush(PetBreed.builder().type(dogType).name("BreedOne " + suffix).sizeGroup("SMALL").build());
        breedTwo = breeds.saveAndFlush(PetBreed.builder().type(dogType).name("BreedTwo " + suffix).sizeGroup("MEDIUM").build());

        petA = pets.saveAndFlush(Pet.builder().owner(userA).breed(breedOne).name("초코A").gender("MALE")
                .birthDate(LocalDate.now().minusMonths(6)).build());
        petB = pets.saveAndFlush(Pet.builder().owner(userB).breed(breedOne).name("초코B").gender("FEMALE")
                .birthDate(LocalDate.now().minusYears(3)).build());
        petC = pets.saveAndFlush(Pet.builder().owner(userC).breed(breedTwo).name("코코C").gender("MALE")
                .birthDate(LocalDate.now().minusYears(8)).build());

        db.update("INSERT INTO insurance_products (name, provider_name, plan_code, active, created_at, updated_at) "
                + "VALUES (?, '가상손해보험', ?, 1, NOW(6), NOW(6))", "가상 후기 상품 " + suffix, "REV-IT-" + suffix);
        productId = db.queryForObject("SELECT id FROM insurance_products WHERE plan_code = ?", Long.class, "REV-IT-" + suffix);
        patellaId = db.queryForObject("SELECT id FROM coverage_items WHERE code = 'PATELLA' AND deleted_at IS NULL", Long.class);
        dentalId = db.queryForObject("SELECT id FROM coverage_items WHERE code = 'DENTAL' AND deleted_at IS NULL", Long.class);

        tokenA = login(userA.getEmail());
        tokenB = login(userB.getEmail());
        tokenC = login(userC.getEmail());
    }

    private Users createUser(String email, String nickname) {
        var user = users.saveAndFlush(Users.builder().email(email).nickname(nickname)
                .passwordHash(encoder.encode(password)).enabled(true).locked(false).build());
        links.saveAndFlush(UserRole.builder().users(user).role(role).build());
        return user;
    }

    private String login(String email) throws Exception {
        var res = req(HttpMethod.POST, "/api/auth/login", Map.of("username", email, "password", password), null);
        assertEquals(200, res.getStatusCode().value());
        return json.readTree(res.getBody()).path("data").path("accessToken").asText();
    }

    @AfterEach
    void cleanup() {
        db.update("DELETE FROM insurance_reviews WHERE product_id = ?", productId);
        db.update("DELETE FROM insurance_products WHERE id = ?", productId);
        for (Users u : Arrays.asList(userA, userB, userC)) {
            if (u != null) {
                db.update("DELETE FROM pets WHERE owner_id = ?", u.getId());
                tokens.deleteAll(tokens.findAllByUsers(u));
                links.deleteAll(links.findByUsersId(u.getId()));
                users.deleteById(u.getId());
            }
        }
        if (breedOne != null) breeds.deleteById(breedOne.getId());
        if (breedTwo != null) breeds.deleteById(breedTwo.getId());
        if (dogType != null) types.deleteById(dogType.getId());
        if (role != null) roles.deleteById(role.getId());
    }

    private ResponseEntity<String> req(HttpMethod method, String path, Object body, String token) {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    @Test
    void breedFilterAggregatesDuplicateNonOwnerAndHiddenExclusionWorkEndToEnd() throws Exception {
        // 1. Non-owner rejected with 403
        var forbidden = req(HttpMethod.POST, "/api/user/pets/" + petA.getId() + "/insurance-reviews",
                Map.of("productId", productId, "rating", 5, "claimStatus", "NONE", "content", "타인 시도"), tokenB);
        assertEquals(403, forbidden.getStatusCode().value());

        // 2. Owner A creates PAID review (breedOne, PATELLA, rating 5)
        var createdA = req(HttpMethod.POST, "/api/user/pets/" + petA.getId() + "/insurance-reviews",
                Map.of("productId", productId, "rating", 5, "claimStatus", "PAID", "claimCoverageItemId", patellaId,
                        "content", "슬개골 지급 후기"), tokenA);
        assertEquals(201, createdA.getStatusCode().value());

        // 3. Duplicate by Owner A rejected with 409
        var dup = req(HttpMethod.POST, "/api/user/pets/" + petA.getId() + "/insurance-reviews",
                Map.of("productId", productId, "rating", 4, "claimStatus", "NONE", "content", "중복 시도"), tokenA);
        assertEquals(409, dup.getStatusCode().value());

        // 4. Owner B creates PARTIAL review (breedOne, PATELLA, rating 3) & Owner C creates DENIED review (breedTwo, DENTAL, rating 1)
        var createdB = req(HttpMethod.POST, "/api/user/pets/" + petB.getId() + "/insurance-reviews",
                Map.of("productId", productId, "rating", 3, "claimStatus", "PARTIAL", "claimCoverageItemId", patellaId,
                        "content", "슬개골 일부 지급"), tokenB);
        assertEquals(201, createdB.getStatusCode().value());
        long reviewBId = json.readTree(createdB.getBody()).path("data").path("reviewId").asLong();

        var createdC = req(HttpMethod.POST, "/api/user/pets/" + petC.getId() + "/insurance-reviews",
                Map.of("productId", productId, "rating", 1, "claimStatus", "DENIED", "claimCoverageItemId", dentalId,
                        "content", "치과 미지급"), tokenC);
        assertEquals(201, createdC.getStatusCode().value());

        // 5. Breed filter (breedOne): 2 reviews, avg 4.0, PAID=1, PARTIAL=1, PATELLA paid=2
        JsonNode byBreed = json.readTree(req(HttpMethod.GET,
                "/api/insurance/products/" + productId + "/reviews?breedId=" + breedOne.getId(), null, null).getBody()).path("data");
        assertEquals(2, byBreed.path("summary").path("totalCount").asInt());
        assertEquals(4.0, byBreed.path("summary").path("averageRating").asDouble(), 0.01);
        assertEquals(1, byBreed.path("summary").path("claimStatusCounts").path("PAID").asInt());
        assertEquals(1, byBreed.path("summary").path("claimStatusCounts").path("PARTIAL").asInt());
        assertEquals(0, byBreed.path("summary").path("claimStatusCounts").path("DENIED").asInt());
        assertEquals(2, byBreed.path("summary").path("coveragePaidCounts").get(0).path("count").asInt());

        // 6. Hide review B -> excluded from list AND aggregate
        db.update("UPDATE insurance_reviews SET visibility = 'HIDDEN' WHERE id = ?", reviewBId);
        JsonNode afterHide = json.readTree(req(HttpMethod.GET,
                "/api/insurance/products/" + productId + "/reviews?breedId=" + breedOne.getId(), null, null).getBody()).path("data");
        assertEquals(1, afterHide.path("summary").path("totalCount").asInt());
        assertEquals(5.0, afterHide.path("summary").path("averageRating").asDouble(), 0.01);
        assertEquals(1, afterHide.path("reviews").size());
        assertEquals(1, afterHide.path("summary").path("coveragePaidCounts").get(0).path("count").asInt());
    }
}
