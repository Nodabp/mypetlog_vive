package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.point.*;
import com.mypetlog.entity.support.Vendor;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopReviewFileService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalShopReviewAccessIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated DB required");}
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean ShopReviewFileService files;
    Long actor,other,productId,categoryId,vendorId,orderId,otherReview;
    String email;
    TransactionTemplate tx;
    final tools.jackson.databind.ObjectMapper json=new tools.jackson.databind.ObjectMapper();
    @BeforeEach void fixture(){
        clearInvocations(files);tx=new TransactionTemplate(manager);email="review-"+UUID.randomUUID()+"@example.invalid";
        tx.executeWithoutResult(s->{
            var a=Users.builder().email(email).nickname("Synthetic reviewer").enabled(true).locked(false).build();em.persist(a);actor=a.getId();
            var b=Users.builder().email("other-"+email).nickname("Synthetic other").enabled(true).locked(false).build();em.persist(b);other=b.getId();
            var v=Vendor.builder().name(email).type("SHOP").approved(true).build();em.persist(v);vendorId=v.getId();
            var c=ShopCategory.builder().name(email).active(true).build();em.persist(c);categoryId=c.getId();
            var p=ShopProduct.builder().name(email).category(c).vendor(v).price(new Money(new BigDecimal("10000"),"KRW")).stock(100).active(true).build();em.persist(p);productId=p.getId();
            var own=order(a,p);orderId=own.getOrder().getId();
            var foreign=order(b,p);var r=ShopReview.builder().orderItem(foreign).rating(3).content("Synthetic private review").imageUrl("/synthetic-owned.png").build();em.persist(r);otherReview=r.getId();
            em.persist(ShopPoint.builder().user(a).balance(100L).build());em.persist(ShopPoint.builder().user(b).balance(999L).build());
            em.persist(ShopPointHistory.builder().user(b).type(ShopPointHistory.Type.EARN).amount(999L).description("Synthetic private history").build());
        });
    }
    ShopOrderItem order(Users owner,ShopProduct product){
        var o=ShopOrder.builder().users(owner).status(ShopOrder.Status.DELIVERED).usedPoint(0L).totalAmount(new Money(new BigDecimal("10000"),"KRW")).discountAmount(new Money(BigDecimal.ZERO,"KRW")).build();em.persist(o);
        var i=ShopOrderItem.builder().order(o).product(product).quantity(1).unitPrice(new Money(new BigDecimal("10000"),"KRW")).build();em.persist(i);return i;
    }
    @AfterEach void cleanup(){if(actor==null)return;tx.executeWithoutResult(s->{
        db.update("DELETE FROM shop_reviews WHERE order_item_id IN (SELECT i.id FROM shop_order_items i JOIN shop_orders o ON i.order_id=o.id WHERE o.user_id IN (?,?))",actor,other);
        db.update("DELETE FROM shop_order_items WHERE order_id IN (SELECT id FROM shop_orders WHERE user_id IN (?,?))",actor,other);
        db.update("DELETE FROM shop_orders WHERE user_id IN (?,?)",actor,other);
        db.update("DELETE FROM shop_point_history WHERE user_id IN (?,?)",actor,other);db.update("DELETE FROM shop_points WHERE user_id IN (?,?)",actor,other);
        db.update("DELETE FROM shop_products WHERE id=?",productId);db.update("DELETE FROM shop_categories WHERE id=?",categoryId);db.update("DELETE FROM vendor WHERE id=?",vendorId);db.update("DELETE FROM users WHERE id IN (?,?)",actor,other);
    });}
    String payload(Long userId,Integer rating,String content){
        var body=new HashMap<String,Object>();body.put("userId",userId);body.put("orderProductId",productId);body.put("rating",rating);body.put("content",content);return json.writeValueAsString(body);
    }
    org.springframework.test.web.servlet.MvcResult create(String body)throws Exception{return mvc.perform(post("/api/shop/reviews").with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();}
    long ownReviewCount(){return db.queryForObject("SELECT COUNT(*) FROM shop_reviews r JOIN shop_order_items i ON r.order_item_id=i.id JOIN shop_orders o ON i.order_id=o.id WHERE o.user_id=?",Long.class,actor);}
    @Test void pointReadsRequireCurrentOwner()throws Exception{
        for(String path:List.of("/api/points/balance","/api/points/history")){
            assertEquals(401,mvc.perform(get(path).param("userId",actor.toString())).andReturn().getResponse().getStatus());
            assertEquals(403,mvc.perform(get(path).param("userId",other.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
            assertEquals(200,mvc.perform(get(path).param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        }
    }
    @Test void forgedReviewAuthorIsForbidden()throws Exception{assertEquals(403,create(payload(other,5,"Forged author")).getResponse().getStatus());assertEquals(0,ownReviewCount());}
    @Test void foreignReviewDeletionStopsBeforeFiles()throws Exception{
        int code=mvc.perform(delete("/api/shop/reviews/"+otherReview).param("userId",other.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        assertAll(()->assertEquals(403,code),()->verifyNoInteractions(files));
        assertEquals(403,mvc.perform(delete("/api/shop/reviews/"+otherReview).param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        verifyNoInteractions(files);
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM shop_reviews WHERE id=?",Integer.class,otherReview));
    }
    @Test void foreignReviewUpdateIsForbiddenEvenWithSpoofedUserId()throws Exception{
        assertEquals(403,mvc.perform(put("/api/shop/reviews/"+otherReview).param("userId",other.toString()).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"content\":\"Tampered\"}")).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(put("/api/shop/reviews/"+otherReview).param("userId",actor.toString()).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"content\":\"Tampered\"}")).andReturn().getResponse().getStatus());
        assertEquals("Synthetic private review",db.queryForObject("SELECT content FROM shop_reviews WHERE id=?",String.class,otherReview));
    }
    @Test void fileMutationsCheckOwnerBeforeFtpBoundary()throws Exception{
        var file=new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1,2,3});
        assertEquals(401,mvc.perform(multipart("/api/review-files/"+otherReview).file(file)).andReturn().getResponse().getStatus());
        int upload=mvc.perform(multipart("/api/review-files/"+otherReview).file(file).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        int deletion=mvc.perform(delete("/api/review-files/"+otherReview).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
        assertAll(()->assertEquals(403,upload),()->assertEquals(403,deletion),()->verifyNoInteractions(files));
    }
    @Test void privateUserReviewsAndPublicProductReviewsAreSeparated()throws Exception{
        assertEquals(401,mvc.perform(get("/api/shop/reviews/user/"+actor)).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(get("/api/shop/reviews/user/"+other).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(get("/api/shop/reviews/user/"+actor).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(get("/api/shop/reviews/product/"+productId)).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(post("/api/shop/reviews/product/search").contentType(MediaType.APPLICATION_JSON).content("{\"productId\":"+productId+"}")).andReturn().getResponse().getStatus());
    }
    @ParameterizedTest @ValueSource(strings={"CREATED","PAID","PACKING","SHIPPED","CANCELED","REFUNDED"})
    void onlyDeliveredOrdersPermitNewReviews(String state)throws Exception{db.update("UPDATE shop_orders SET status=? WHERE id=?",state,orderId);assertEquals(409,create(payload(actor,5,"Review")).getResponse().getStatus());assertEquals(0,ownReviewCount());}
    @ParameterizedTest @ValueSource(ints={0,6})
    void invalidRatingDoesNotCreateReview(int rating)throws Exception{assertEquals(400,create(payload(actor,rating,"Review")).getResponse().getStatus());assertEquals(0,ownReviewCount());}
    @Test void nullRatingBlankOrLongContentAreBadRequest()throws Exception{
        for(String body:List.of(payload(actor,null,"Review"),payload(actor,5," "),payload(actor,5,"x".repeat(1001))))assertEquals(400,create(body).getResponse().getStatus());assertEquals(0,ownReviewCount());
    }
    @Test void deliveredReviewCreateUpdateDeleteRoundTrip()throws Exception{
        var first=create(payload(actor,5,"Delivered review"));assertEquals(200,first.getResponse().getStatus());long id=json.readTree(first.getResponse().getContentAsString()).path("data").path("reviewId").asLong();assertTrue(id>0);
        assertEquals(409,create(payload(actor,4,"Duplicate")).getResponse().getStatus());
        assertEquals(200,mvc.perform(put("/api/shop/reviews/"+id).param("userId",actor.toString()).with(user(email).roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4,\"content\":\"Updated review\"}")).andReturn().getResponse().getStatus());
        assertEquals("Updated review",db.queryForObject("SELECT content FROM shop_reviews WHERE id=?",String.class,id));
        when(files.uploadReviewImage(eq(id),any())).thenReturn(ShopReviewDTO.builder().reviewId(id).imageUrl("/synthetic.png").build());
        assertEquals(200,mvc.perform(multipart("/api/review-files/"+id).file(new MockMultipartFile("file","synthetic.png","image/png",new byte[]{1})).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(delete("/api/shop/reviews/"+id).param("userId",actor.toString()).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        verify(files).uploadReviewImage(eq(id),any());verify(files).deleteReviewImage(id);assertEquals(0,ownReviewCount());
    }
    @Test void anotherDeliveredPurchaseCanReceiveItsOwnReview()throws Exception{
        assertEquals(200,create(payload(actor,5,"First purchase")).getResponse().getStatus());
        tx.executeWithoutResult(s->order(em.find(Users.class,actor),em.find(ShopProduct.class,productId)));
        assertEquals(200,create(payload(actor,4,"Second purchase")).getResponse().getStatus());assertEquals(2,ownReviewCount());
    }
    @Test void simultaneousDuplicateReviewsCreateOneRow()throws Exception{
        var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);String body=payload(actor,5,"Concurrent review");
        try{Callable<Integer> request=()->{start.await();return create(body).getResponse().getStatus();};var a=pool.submit(request);var b=pool.submit(request);start.countDown();var codes=new ArrayList<>(List.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS)));Collections.sort(codes);assertEquals(List.of(200,409),codes);assertEquals(1,ownReviewCount());}finally{pool.shutdownNow();}
    }
    @Test void invalidSortAndOversizePageAreRejectedWithoutEchoingInput()throws Exception{
        String input="id INTERSECT SELECT x";
        var response=mvc.perform(get("/api/shop/reviews/product/"+productId).param("sortBy",input)).andReturn().getResponse();assertEquals(400,response.getStatus());assertFalse(response.getContentAsString().contains(input));
        assertEquals(400,mvc.perform(post("/api/shop/reviews/product/search").contentType(MediaType.APPLICATION_JSON).content("{\"productId\":"+productId+",\"sortBy\":\"unknown\"}")).andReturn().getResponse().getStatus());
        assertEquals(400,mvc.perform(get("/api/shop/reviews/product/"+productId).param("size","101")).andReturn().getResponse().getStatus());
    }
    @Test void imageUrlCannotBeInjectedThroughReviewJson()throws Exception{
        var body=json.readTree(payload(actor,5,"Review")).deepCopy();
        ((tools.jackson.databind.node.ObjectNode)body).put("imageUrl","https://example.invalid/untrusted.png");
        assertEquals(400,create(json.writeValueAsString(body)).getResponse().getStatus());assertEquals(0,ownReviewCount());
    }
}
