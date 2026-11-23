package com.mypetlog.mypetlogadmin.board;

import com.mypetlog.entity.board.*;
import com.mypetlog.entity.pet.PetType;
import com.mypetlog.entity.user.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS", matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc
class LocalAdminBoardIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Admin board tests require the dedicated local DB");
    }
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    @Autowired PlatformTransactionManager transactions;
    private Users actor, other;
    private BoardCategory category, secondCategory;
    private PetType type;
    private final List<Long> ownedRoles = new ArrayList<>();
    private MockHttpSession session;
    private String suffix;

    private Role role(String code) {
        var existing = em.createQuery("select r from Role r where r.code=:code", Role.class)
                .setParameter("code", code).getResultList();
        if (!existing.isEmpty()) return existing.get(0);
        var role = Role.builder().code(code).name("Synthetic admin board role").build();
        em.persist(role); ownedRoles.add(role.getId()); return role;
    }
    @BeforeEach void prepare() throws Exception {
        suffix=UUID.randomUUID().toString().replace("-", "");
        String password="Synthetic-board!"+suffix;
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            actor=Users.builder().email("admin-board-"+suffix+"@example.invalid").nickname("Synthetic administrator")
                    .passwordHash(encoder.encode(password)).enabled(true).locked(false).build();
            other=Users.builder().email("other-board-"+suffix+"@example.invalid").nickname("Synthetic other author")
                    .enabled(true).locked(false).build();
            em.persist(actor); em.persist(other);
            em.persist(UserRole.builder().users(actor).role(role("ADMIN")).build());
            category=BoardCategory.builder().name("Synthetic category "+suffix).build();
            secondCategory=BoardCategory.builder().name("Synthetic second "+suffix).build();
            em.persist(category); em.persist(secondCategory);
            type=PetType.builder().code("BOARD_IT_"+suffix).name("Synthetic pet type").build(); em.persist(type);
        });
        var page=mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        var initial=(MockHttpSession)page.getRequest().getSession(false);
        var result=mvc.perform(post("/login").session(initial).param("_csrf", token(page))
                .param("username", actor.getEmail()).param("password", password))
                .andExpect(redirectedUrl("/")).andReturn();
        session=(MockHttpSession)result.getRequest().getSession(false);
        assertNotNull(session);
    }
    @AfterEach void cleanup() {
        if (session!=null && !session.isInvalid()) session.invalidate();
        if (actor!=null && other!=null) {
            db.update("DELETE FROM board_likes WHERE board_id IN (SELECT id FROM boards WHERE author_id IN (?,?))", actor.getId(), other.getId());
            db.update("DELETE FROM boards WHERE author_id IN (?,?)", actor.getId(), other.getId());
            db.update("DELETE FROM user_roles WHERE user_id IN (?,?)", actor.getId(), other.getId());
            db.update("DELETE FROM users WHERE id IN (?,?)", actor.getId(), other.getId());
        }
        if (category!=null) db.update("DELETE FROM board_categories WHERE id=?",category.getId());
        if (secondCategory!=null) db.update("DELETE FROM board_categories WHERE id=?",secondCategory.getId());
        if (type!=null) db.update("DELETE FROM pet_types WHERE id=?",type.getId());
        for(Long id:ownedRoles) db.update("DELETE FROM roles WHERE id=?",id);
    }
    private static String token(MvcResult page) throws Exception {
        var matcher=Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(page.getResponse().getContentAsString());
        assertTrue(matcher.find(),"Rendered page must contain a CSRF token"); return matcher.group(1);
    }
    private MvcResult page(String path) throws Exception {return mvc.perform(get(path).session(session)).andExpect(status().isOk()).andReturn();}
    private long board(Users owner,String title) {
        return new TransactionTemplate(transactions).execute(status -> {
            var board=Board.builder().author(em.getReference(Users.class,owner.getId()))
                    .category(em.getReference(BoardCategory.class,category.getId())).title(title).content("Synthetic content")
                    .viewCount(7L).likeCount(0L).commentCount(0L).build();em.persist(board);em.flush();return board.getId();
        });
    }
    @Test void renderedCreateEditDetailAndDeleteRoundTrip() throws Exception {
        var form=page("/admin/board/create");
        var created=mvc.perform(post("/admin/board/create").session(session).param("_csrf",token(form))
                .param("title","<script>synthetic</script>").param("content","한글 본문\nSynthetic 🐾")
                .param("categoryId",category.getId().toString()).param("petTypesId",type.getId().toString())
                .param("authorId",other.getId().toString()).param("viewCount","999").param("id","1"))
                .andExpect(status().is3xxRedirection()).andReturn();
        String location=created.getResponse().getRedirectedUrl();assertNotNull(location);
        long id=Long.parseLong(location.substring(location.lastIndexOf('/')+1));
        assertEquals(actor.getId(),db.queryForObject("SELECT author_id FROM boards WHERE id=?",Long.class,id));
        assertEquals(0L,db.queryForObject("SELECT view_count FROM boards WHERE id=?",Long.class,id));
        var detail=page(location);String html=detail.getResponse().getContentAsString();
        assertTrue(html.contains("&lt;script&gt;synthetic&lt;/script&gt;"));assertFalse(html.contains("<script>synthetic</script>"));
        var edit=page(location+"/edit");
        mvc.perform(post(location+"/edit").session(session).param("_csrf",token(edit))
                .param("title","Changed "+suffix).param("content","Changed content")
                .param("categoryId",secondCategory.getId().toString()).param("petTypesId","")
                .param("authorId",other.getId().toString()).param("viewCount","123"))
                .andExpect(redirectedUrl(location));
        assertEquals(secondCategory.getId(),db.queryForObject("SELECT category_id FROM boards WHERE id=?",Long.class,id));
        assertNull(db.queryForObject("SELECT pet_types_id FROM boards WHERE id=?",Long.class,id));
        assertEquals(actor.getId(),db.queryForObject("SELECT author_id FROM boards WHERE id=?",Long.class,id));
        assertEquals(0L,db.queryForObject("SELECT view_count FROM boards WHERE id=?",Long.class,id));
        detail=page(location);
        mvc.perform(post(location+"/delete").session(session).param("_csrf",token(detail)))
                .andExpect(redirectedUrl("/admin/board/list"));
        mvc.perform(get(location).session(session)).andExpect(status().isNotFound());
    }
    @Test void invalidInputPreservesFormAndDoesNotInsert() throws Exception {
        mvc.perform(post("/admin/board/create").session(session).with(csrf())
                .param("title", "").param("content","Keep this input").param("categoryId",category.getId().toString()))
                .andExpect(status().isBadRequest()).andExpect(content().string(containsString("Keep this input")))
                .andExpect(model().attributeHasFieldErrors("boardForm","title"));
        mvc.perform(post("/admin/board/create").session(session).with(csrf())
                .param("title","x".repeat(151)).param("content","Valid"))
                .andExpect(status().isBadRequest()).andExpect(model().attributeHasFieldErrors("boardForm","title","categoryId"));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM boards WHERE author_id=?",Integer.class,actor.getId()));
    }
    @Test void missingCategoryAndPetTypeAreFormErrors() throws Exception {
        for(String field:List.of("categoryId","petTypesId")) {
            var request=post("/admin/board/create").session(session).with(csrf()).param("title","Synthetic")
                    .param("content","Keep content").param("categoryId",field.equals("categoryId") ? Long.toString(Long.MAX_VALUE) : category.getId().toString());
            if (field.equals("petTypesId")) request.param(field,Long.toString(Long.MAX_VALUE));
            mvc.perform(request).andExpect(status().isBadRequest()).andExpect(model().attributeHasFieldErrors("boardForm",field));
        }
    }
    @Test void invalidEditLeavesStoredValuesUnchanged() throws Exception {
        long id=board(other,"Original "+suffix);
        mvc.perform(post("/admin/board/"+id+"/edit").session(session).with(csrf()).param("title","Changed")
                .param("content","Changed").param("categoryId",Long.toString(Long.MAX_VALUE)))
                .andExpect(status().isBadRequest()).andExpect(model().attributeHasFieldErrors("boardForm","categoryId"));
        assertEquals("Original "+suffix,db.queryForObject("SELECT title FROM boards WHERE id=?",String.class,id));
        assertEquals(7L,db.queryForObject("SELECT view_count FROM boards WHERE id=?",Long.class,id));
    }
    @Test void missingBoardIsNotFoundForReadEditAndDelete() throws Exception {
        String missing="/admin/board/"+Long.MAX_VALUE;
        mvc.perform(get(missing).session(session)).andExpect(status().isNotFound());
        mvc.perform(get(missing+"/edit").session(session)).andExpect(status().isNotFound());
        mvc.perform(post(missing+"/delete").session(session).with(csrf())).andExpect(status().isNotFound());
    }
    @Test void paginationUsesOneBasedLinksAndDistinctRows() throws Exception {
        board(actor,"A "+suffix);long second=board(actor,"B "+suffix);board(actor,"C "+suffix);
        var result=mvc.perform(get("/admin/board/list").session(session).param("page","2").param("size","1")
                .param("sortBy","id").param("asc","false")).andExpect(status().isOk()).andReturn();
        var page=(com.mypetlog.common.core.api.PageResponse<?>)result.getModelAndView().getModel().get("page");
        assertEquals(1,page.getPage());
        assertEquals(second,((com.mypetlog.mypetlogadmin.board.dto.BoardDTO)page.getContent().get(0)).getId());
        assertTrue(result.getResponse().getContentAsString().contains("page=2&amp;size=1"));
        page("/admin/board/popular");
    }
    @Test void unsafeSortingIsRejectedAndPageSizeIsBounded() throws Exception {
        mvc.perform(get("/admin/board/list").session(session).param("sortBy","author.passwordHash"))
                .andExpect(status().isBadRequest());
        var result=mvc.perform(get("/admin/board/list").session(session).param("size","10000"))
                .andExpect(status().isOk()).andReturn();
        var page=(com.mypetlog.common.core.api.PageResponse<?>)result.getModelAndView().getModel().get("page");
        assertEquals(100,page.getSize());
    }
    @Test void ordinaryUserCannotCreateWithValidCsrf() throws Exception {
        mvc.perform(post("/admin/board/create").with(user("ordinary").roles("USER")).with(csrf())
                .param("title","Denied").param("content","Denied").param("categoryId",category.getId().toString()))
                .andExpect(status().isForbidden());
    }
    @Test void linkedRowsPreventDeletionWithoutClaimingSuccess() throws Exception {
        long id=board(actor,"Linked "+suffix);
        new TransactionTemplate(transactions).executeWithoutResult(status -> em.persist(BoardLike.builder()
                .board(em.getReference(Board.class,id)).users(em.getReference(Users.class,other.getId())).build()));
        mvc.perform(post("/admin/board/"+id+"/delete").session(session).with(csrf()))
                .andExpect(redirectedUrl("/admin/board/"+id)).andExpect(flash().attributeExists("errorMessage"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM boards WHERE id=?",Integer.class,id));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM board_likes WHERE board_id=?",Integer.class,id));
    }
}
