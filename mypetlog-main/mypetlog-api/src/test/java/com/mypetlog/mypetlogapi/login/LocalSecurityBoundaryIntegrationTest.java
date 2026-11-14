package com.mypetlog.mypetlogapi.login;

import com.mypetlog.mypetlogapi.member.service.SocialLinkService;
import com.mypetlog.mypetlogapi.shop.service.ShopProductFileService;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Security filters are real; mutating business/storage services never reach external systems. */
@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalSecurityBoundaryIntegrationTest {
    static {
        if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Dedicated local DB required");
    }
    @Autowired MockMvc mvc;
    @MockitoBean SocialLinkService links;
    @MockitoBean ShopProductFileService productFiles;
    @BeforeEach void resetCalls(){clearInvocations(links,productFiles);}
    @AfterEach void noUnverifiedLink(){verifyNoInteractions(links);}

    @ParameterizedTest @ValueSource(strings={"kakao","google"})
    void directSocialLinkIsDeniedForEverySignedInRole(String provider)throws Exception {
        for(String role:new String[]{"USER","ADMIN"}) {
            var response=mvc.perform(post("/api/members/social/"+provider)
                    .with(user("synthetic@example.invalid").roles(role))
                    .param("userId","1").param("providerUserId","unverified-provider-id")
                    .param("email","synthetic@example.invalid").param("avatarUrl","/synthetic.png"))
                    .andReturn().getResponse();
            assertEquals(403,response.getStatus());
            assertTrue(response.getContentType().startsWith("application/json"));
            assertFalse(new tools.jackson.databind.ObjectMapper().readTree(response.getContentAsString()).path("success").asBoolean());
            assertNull(response.getHeader("Location"));
        }
    }
    @ParameterizedTest @ValueSource(strings={"kakao","google"})
    void anonymousSocialLinkRequiresAuthentication(String provider)throws Exception {
        assertEquals(401,mvc.perform(post("/api/members/social/"+provider)
                .param("userId","1").param("providerUserId","unverified-provider-id")
                .param("email","synthetic@example.invalid").param("avatarUrl","/synthetic.png"))
                .andReturn().getResponse().getStatus());
    }
    MockMultipartFile image(){return new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1});}
    @Test void ordinaryUserCannotUploadProductImage()throws Exception {
        var response=mvc.perform(multipart("/api/product-files/1").file(image())
                .with(user("synthetic@example.invalid").roles("USER"))).andReturn().getResponse();
        assertEquals(403,response.getStatus());assertNull(response.getHeader("Location"));
        assertTrue(response.getContentType().startsWith("application/json"));verifyNoInteractions(productFiles);
    }
    @Test void ordinaryUserCannotDeleteProductImage()throws Exception {
        var response=mvc.perform(delete("/api/product-files/1").param("imageUrl","test-only/unregistered.png")
                .with(user("synthetic@example.invalid").roles("USER"))).andReturn().getResponse();
        assertEquals(403,response.getStatus());assertNull(response.getHeader("Location"));verifyNoInteractions(productFiles);
    }
    @Test void anonymousProductImageMutationRequiresAuthentication()throws Exception {
        assertEquals(401,mvc.perform(multipart("/api/product-files/1").file(image())).andReturn().getResponse().getStatus());
        assertEquals(401,mvc.perform(delete("/api/product-files/1").param("imageUrl","test-only/unregistered.png")).andReturn().getResponse().getStatus());verifyNoInteractions(productFiles);
    }
    @Test void administratorCanReachProductImageService()throws Exception {
        when(productFiles.uploadProductImage(eq(1L),any())).thenReturn(new ShopProductDTO());
        assertEquals(200,mvc.perform(multipart("/api/product-files/1").file(image()).with(user("synthetic-admin@example.invalid").roles("ADMIN"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(delete("/api/product-files/1").param("imageUrl","test-only/registered.png").with(user("synthetic-admin@example.invalid").roles("ADMIN"))).andReturn().getResponse().getStatus());
        verify(productFiles).uploadProductImage(eq(1L),any());verify(productFiles).deleteProductImage(1L,"test-only/registered.png");
    }
    @Test void administratorReceivesNotFoundForUnregisteredImage()throws Exception {
        doThrow(new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.NOT_FOUND))
                .when(productFiles).deleteProductImage(1L,"test-only/unregistered.png");
        assertEquals(404,mvc.perform(delete("/api/product-files/1").param("imageUrl","test-only/unregistered.png")
                .with(user("synthetic-admin@example.invalid").roles("ADMIN"))).andReturn().getResponse().getStatus());
    }
    @Test void administratorReceivesBadRequestForInvalidUpload()throws Exception {
        when(productFiles.uploadProductImage(eq(1L),any())).thenThrow(new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_FILE_TYPE));
        assertEquals(400,mvc.perform(multipart("/api/product-files/1").file(image())
                .with(user("synthetic-admin@example.invalid").roles("ADMIN"))).andReturn().getResponse().getStatus());
    }
    @ParameterizedTest @ValueSource(strings={"kakao","google"})
    void publicOAuthEntryUrlsRemainAvailable(String provider)throws Exception {
        var response=mvc.perform(get("/api/oauth/"+provider)).andReturn().getResponse();
        assertEquals(200,response.getStatus());assertTrue(response.getContentAsString().endsWith("/oauth2/authorization/"+provider));
    }
    @Test void publicCatalogRemainsAvailable()throws Exception {
        assertEquals(200,mvc.perform(get("/api/shop/products")).andReturn().getResponse().getStatus());
    }
}
