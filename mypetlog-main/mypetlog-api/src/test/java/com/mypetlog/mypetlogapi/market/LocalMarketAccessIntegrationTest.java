package com.mypetlog.mypetlogapi.market;

import com.mypetlog.entity.market.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.mypetlogapi.market.service.MarketFileService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class LocalMarketAccessIntegrationTest {
    static { if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated DB required"); }
    @Autowired EntityManager em;
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager manager;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean MarketFileService files;
    @MockitoBean com.mypetlog.mypetlogapi.file.FtpFileUploader uploader;
    final tools.jackson.databind.ObjectMapper json=new tools.jackson.databind.ObjectMapper();
    TransactionTemplate tx;
    Long seller,buyer,outsider,product,foreignProduct,comment,transaction;
    String sellerEmail,buyerEmail,outsiderEmail;
    @BeforeEach void fixture(){
        doNothing().when(files).deleteFilesByProductId(anyLong());
        clearInvocations(files,uploader);tx=new TransactionTemplate(manager);
        String suffix=UUID.randomUUID().toString();sellerEmail="seller-"+suffix+"@example.invalid";buyerEmail="buyer-"+suffix+"@example.invalid";outsiderEmail="outsider-"+suffix+"@example.invalid";
        tx.executeWithoutResult(s->{
            var a=account(sellerEmail);seller=a.getId();var b=account(buyerEmail);buyer=b.getId();var c=account(outsiderEmail);outsider=c.getId();
            var p=item(a,"Synthetic market own");product=p.getId();foreignProduct=item(b,"Synthetic market foreign").getId();
            var cm=MarketComment.builder().product(p).author(b).content("Private fixture comment").build();em.persist(cm);comment=cm.getId();
            var tr=MarketTransaction.builder().product(p).buyer(b).agreedPrice(new Money(new BigDecimal("12000"),"KRW")).status(MarketTransaction.Status.REQUESTED).note("Private synthetic note").build();em.persist(tr);transaction=tr.getId();
        });
    }
    Users account(String email){var u=Users.builder().email(email).nickname("Synthetic market user").enabled(true).locked(false).build();em.persist(u);return u;}
    MarketProduct item(Users seller,String title){var p=MarketProduct.builder().seller(seller).title(title).description("Synthetic body").price(new Money(new BigDecimal("12000"),"KRW")).conditionGrade("USED").status(MarketProduct.Status.ACTIVE).build();em.persist(p);return p;}
    @AfterEach void cleanup(){if(seller==null)return;tx.executeWithoutResult(s->{
        for(String table:List.of("market_comments","market_favorites","market_transactions"))db.update("DELETE FROM "+table+" WHERE product_id IN (SELECT id FROM market_product WHERE seller_id IN (?,?,?))",seller,buyer,outsider);
        db.update("DELETE FROM market_product WHERE seller_id IN (?,?,?)",seller,buyer,outsider);db.update("DELETE FROM users WHERE id IN (?,?,?)",seller,buyer,outsider);
    });}
    String body(Long sellerId,String title,Object price){return json.writeValueAsString(Map.of("sellerId",sellerId,"title",title,"description","Synthetic edited body","price",price,"conditionGrade","USED"));}
    String response(org.springframework.test.web.servlet.MvcResult result)throws Exception{return result.getResponse().getContentAsString();}
    @Test void privateRoutesRequireLogin()throws Exception {
        for(String path:List.of("/api/market/products/my-products","/api/market/favorites/my","/api/market/favorites/"+product+"/status","/api/market/transactions/my","/api/market/transactions/"+transaction))
            assertEquals(401,mvc.perform(get(path)).andReturn().getResponse().getStatus(),path);
    }
    @Test void transactionReadIsLimitedToBuyerAndSeller()throws Exception {
        for(String email:List.of(sellerEmail,buyerEmail))assertEquals(200,mvc.perform(get("/api/market/transactions/"+transaction).with(user(email).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(get("/api/market/transactions/"+transaction).with(user(outsiderEmail).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void currentPrincipalCanCreateEditAndReadOwnListing()throws Exception {
        var created=mvc.perform(post("/api/market/products").with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Synthetic creation",15000))).andReturn();assertEquals(200,created.getResponse().getStatus());
        var data=json.readTree(response(created)).path("data");Long id=data.path("id").asLong();assertEquals(seller.longValue(),data.path("sellerId").asLong());
        assertEquals(200,mvc.perform(put("/api/market/products/"+id).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Synthetic edited",16000))).andReturn().getResponse().getStatus());
        assertEquals("Synthetic edited",db.queryForObject("SELECT title FROM market_product WHERE id=?",String.class,id));
        var mine=mvc.perform(get("/api/market/products/my-products").with(user(sellerEmail).roles("USER"))).andReturn();assertEquals(200,mine.getResponse().getStatus());assertEquals(2,json.readTree(response(mine)).path("data").path("totalElements").asInt());
        assertEquals(204,mvc.perform(delete("/api/market/products/"+id).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());verify(files).deleteFilesByProductId(id);
    }
    @Test void forgedSellerIsRejected()throws Exception {
        assertEquals(403,mvc.perform(post("/api/market/products").with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(buyer,"Forged seller",1))).andReturn().getResponse().getStatus());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_product WHERE seller_id=?",Integer.class,seller));
    }
    @Test void foreignProductChangesAndFilesAreRejected()throws Exception {
        assertEquals(403,mvc.perform(put("/api/market/products/"+foreignProduct).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Tampered",1))).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(delete("/api/market/products/"+foreignProduct).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(delete("/api/market/files/"+foreignProduct).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());verifyNoInteractions(files);
    }
    @Test void sellerMayDeleteOwnFiles()throws Exception {
        assertEquals(200,mvc.perform(delete("/api/market/files/"+product).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());verify(files).deleteFilesByProductId(product);
    }
    @Test void realPrincipalCanWriteAndEditOwnComment()throws Exception {
        var created=mvc.perform(post("/api/market/comments/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Synthetic comment")).andReturn();assertEquals(200,created.getResponse().getStatus());
        var data=json.readTree(response(created)).path("data");long id=data.path("id").asLong();assertEquals(seller.longValue(),data.path("authorId").asLong());
        assertEquals(200,mvc.perform(put("/api/market/comments/"+id).with(user(sellerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Edited comment")).andReturn().getResponse().getStatus());
        assertEquals("Edited comment",db.queryForObject("SELECT content FROM market_comments WHERE id=?",String.class,id));
        assertEquals(204,mvc.perform(delete("/api/market/comments/"+id).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void foreignCommentMutationIsRejected()throws Exception {
        assertEquals(403,mvc.perform(put("/api/market/comments/"+comment).with(user(sellerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Tampered")).andReturn().getResponse().getStatus());
        assertEquals(403,mvc.perform(delete("/api/market/comments/"+comment).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void favoritesArePrivateAndRepeatedRequestsAreIdempotent()throws Exception {
        for(int i=0;i<2;i++)assertEquals(200,mvc.perform(post("/api/market/favorites/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_favorites WHERE product_id=?",Integer.class,product));
        var mine=mvc.perform(get("/api/market/favorites/my").with(user(buyerEmail).roles("USER"))).andReturn();assertEquals(200,mine.getResponse().getStatus());assertEquals(1,json.readTree(response(mine)).path("data").path("totalElements").asInt());
        var others=mvc.perform(get("/api/market/favorites/my").with(user(sellerEmail).roles("USER"))).andReturn();assertEquals(0,json.readTree(response(others)).path("data").path("totalElements").asInt());
        for(int i=0;i<2;i++)assertEquals(200,mvc.perform(delete("/api/market/favorites/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM market_favorites WHERE product_id=?",Integer.class,product));
    }
    @Test void concurrentFavoritesRemainUnique()throws Exception {
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var start=new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Integer> request=()->{start.await();return mvc.perform(post("/api/market/favorites/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus();};
            var first=pool.submit(request);var second=pool.submit(request);start.countDown();
            assertEquals(200,first.get(30,java.util.concurrent.TimeUnit.SECONDS));assertEquals(200,second.get(30,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_favorites WHERE product_id=?",Integer.class,product));
        } finally { pool.shutdownNow(); }
    }
    @Test void transactionRequestUsesAuthenticatedBuyer()throws Exception {
        var result=mvc.perform(post("/api/market/transactions/"+foreignProduct).with(user(sellerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Synthetic request")).andReturn();assertEquals(200,result.getResponse().getStatus());
        assertEquals(seller.longValue(),json.readTree(response(result)).path("data").path("buyerId").asLong());
    }
    @Test void publicListingsAndCommentsRemainReadable()throws Exception {
        for(String path:List.of("/api/market/products/all","/api/market/products/"+product,"/api/market/comments/"+product))assertEquals(200,mvc.perform(get(path)).andReturn().getResponse().getStatus());
    }
    @Test void invalidProductAndCommentInputsReturn400()throws Exception {
        for(String input:List.of(body(seller," ",1),body(seller,"Too little",-1),body(seller,"Too precise","1.12345")))
            assertEquals(400,mvc.perform(post("/api/market/products").with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(input)).andReturn().getResponse().getStatus());
        for(String content:List.of(" ","a".repeat(1001)))assertEquals(400,mvc.perform(post("/api/market/comments/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content(content)).andReturn().getResponse().getStatus());
    }
    @Test void marketSortAndPagingAreBounded()throws Exception {
        for(String path:List.of("/api/market/products/all","/api/market/comments/"+product,"/api/market/favorites/my","/api/market/transactions/my")){
            assertEquals(400,mvc.perform(get(path).param("sortBy","author.passwordHash").with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
            assertEquals(400,mvc.perform(get(path).param("size","101").with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        }
    }
    int state(Long id,String status,String email)throws Exception {
        return mvc.perform(patch("/api/market/transactions/"+id+"/status").param("status",status).with(user(email).roles("USER"))).andReturn().getResponse().getStatus();
    }
    void productStatus(String expected){assertEquals(expected,db.queryForObject("SELECT status FROM market_product WHERE id=?",String.class,product));}
    Long requestAs(String email)throws Exception {
        var result=mvc.perform(post("/api/market/transactions/"+product).with(user(email).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Synthetic direct trade")).andReturn();assertEquals(200,result.getResponse().getStatus());
        return json.readTree(response(result)).path("data").path("transactionId").asLong();
    }
    @Test void sellerControlsReservationAndCompletion()throws Exception {
        assertEquals(403,state(transaction,"CONFIRMED",buyerEmail));assertEquals(409,state(transaction,"COMPLETED",sellerEmail));
        assertEquals(200,state(transaction,"CONFIRMED",sellerEmail));productStatus("RESERVED");
        assertEquals(200,state(transaction,"CONFIRMED",sellerEmail));assertEquals(403,state(transaction,"COMPLETED",buyerEmail));
        assertEquals(200,state(transaction,"COMPLETED",sellerEmail));productStatus("SOLD");
        assertEquals(200,state(transaction,"COMPLETED",sellerEmail));assertEquals(409,state(transaction,"CANCELED",buyerEmail));productStatus("SOLD");
    }
    @Test void buyerCancellationRestoresOnlyItsOwnReservation()throws Exception {
        assertEquals(200,state(transaction,"CONFIRMED",sellerEmail));assertEquals(403,state(transaction,"CANCELED",sellerEmail));
        assertEquals(200,state(transaction,"CANCELED",buyerEmail));productStatus("ACTIVE");
        Long next=requestAs(outsiderEmail);assertEquals(200,state(next,"CONFIRMED",sellerEmail));productStatus("RESERVED");
        assertEquals(200,state(transaction,"CANCELED",buyerEmail));productStatus("RESERVED");
    }
    @Test void forbiddenTransitionsAndUnrelatedActorsAreRejected()throws Exception {
        assertEquals(403,state(transaction,"CONFIRMED",outsiderEmail));assertEquals(403,state(transaction,"CANCELED",outsiderEmail));
        assertEquals(409,state(transaction,"PAID",buyerEmail));assertEquals(409,state(transaction,"PAID",sellerEmail));
        assertEquals(200,state(transaction,"CANCELED",buyerEmail));assertEquals(409,state(transaction,"CONFIRMED",sellerEmail));
        productStatus("ACTIVE");
    }
    @Test void ownAndUnavailableProductRequestsAreRejected()throws Exception {
        assertEquals(403,mvc.perform(post("/api/market/transactions/"+product).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,state(transaction,"CONFIRMED",sellerEmail));
        assertEquals(409,mvc.perform(post("/api/market/transactions/"+product).with(user(outsiderEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(transaction.longValue(),requestAs(buyerEmail).longValue());
    }
    @Test void repeatedRequestPreservesAgreedPriceSnapshot()throws Exception {
        assertEquals(transaction.longValue(),requestAs(buyerEmail).longValue());
        assertEquals(200,mvc.perform(put("/api/market/products/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Repriced",14000))).andReturn().getResponse().getStatus());
        assertEquals(transaction.longValue(),requestAs(buyerEmail).longValue());
        assertEquals(0,new BigDecimal("12000").compareTo(db.queryForObject("SELECT amount FROM market_transactions WHERE id=?",BigDecimal.class,transaction)));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_transactions WHERE product_id=? AND buyer_id=?",Integer.class,product,buyer));
    }
    @Test void transactionHistoryPreventsProductDeletion()throws Exception {
        assertEquals(409,mvc.perform(delete("/api/market/products/"+product).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_transactions WHERE id=?",Integer.class,transaction));verifyNoInteractions(files);
    }
    @Test void productEditCannotBypassTradeState()throws Exception {
        for(String state:List.of("RESERVED","SOLD")){
            String input=body(seller,"Bypass",12000).replace("\"conditionGrade\":\"USED\"","\"conditionGrade\":\"USED\",\"status\":\""+state+"\"");
            assertEquals(409,mvc.perform(put("/api/market/products/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(input)).andReturn().getResponse().getStatus());
        }
        assertEquals(200,state(transaction,"CONFIRMED",sellerEmail));
        assertEquals(200,mvc.perform(put("/api/market/products/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Edited description",12000))).andReturn().getResponse().getStatus());productStatus("RESERVED");
        assertEquals(409,mvc.perform(put("/api/market/products/"+product).with(user(sellerEmail).roles("USER")).contentType(MediaType.APPLICATION_JSON).content(body(seller,"Cannot reprice",13000))).andReturn().getResponse().getStatus());
    }
    @Test void concurrentReservationsHaveOnlyOneWinner()throws Exception {
        Long otherRequest=requestAs(outsiderEmail);var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var start=new java.util.concurrent.CountDownLatch(1);
        try {
            var first=pool.submit(()->{start.await();return state(transaction,"CONFIRMED",sellerEmail);});
            var second=pool.submit(()->{start.await();return state(otherRequest,"CONFIRMED",sellerEmail);});start.countDown();
            var results=List.of(first.get(30,java.util.concurrent.TimeUnit.SECONDS),second.get(30,java.util.concurrent.TimeUnit.SECONDS));assertTrue(results.contains(200));assertTrue(results.contains(409));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_transactions WHERE product_id=? AND status='CONFIRMED'",Integer.class,product));productStatus("RESERVED");
        } finally {pool.shutdownNow();}
    }
    @Test void concurrentRepeatedRequestsCreateOneRow()throws Exception {
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var start=new java.util.concurrent.CountDownLatch(1);
        try {
            var first=pool.submit(()->{start.await();return requestAs(outsiderEmail);});var second=pool.submit(()->{start.await();return requestAs(outsiderEmail);});start.countDown();
            assertEquals(first.get(30,java.util.concurrent.TimeUnit.SECONDS),second.get(30,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM market_transactions WHERE product_id=? AND buyer_id=?",Integer.class,product,outsider));
        } finally {pool.shutdownNow();}
    }
    @Test void oversizedTransactionNoteIsRejected()throws Exception {
        assertEquals(400,mvc.perform(post("/api/market/transactions/"+product).with(user(outsiderEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("a".repeat(401))).andReturn().getResponse().getStatus());
    }

    @Test void hiddenProductIsVisibleOnlyToItsSeller()throws Exception {
        db.update("UPDATE market_product SET status='HIDDEN' WHERE id=?",product);
        assertEquals(404,mvc.perform(get("/api/market/products/"+product)).andReturn().getResponse().getStatus());
        assertEquals(404,mvc.perform(get("/api/market/products/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(get("/api/market/products/"+product).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        var searched=mvc.perform(get("/api/market/products/search").param("keyword","Synthetic market own")).andReturn();assertEquals(0,json.readTree(response(searched)).path("data").path("totalElements").asInt());
        var all=mvc.perform(get("/api/market/products/all").param("size","100")).andReturn();for(var row:json.readTree(response(all)).path("data").path("content"))assertNotEquals(product.longValue(),row.path("id").asLong());
    }
    @Test void hiddenCommentsAndFilesDoNotLeak()throws Exception {
        db.update("UPDATE market_product SET status='HIDDEN' WHERE id=?",product);
        for(String path:List.of("/api/market/comments/"+product,"/api/market/files/"+product))assertEquals(404,mvc.perform(get(path)).andReturn().getResponse().getStatus());verifyNoInteractions(files);
        assertEquals(404,mvc.perform(post("/api/market/comments/"+product).with(user(buyerEmail).roles("USER")).contentType(MediaType.TEXT_PLAIN).content("Must not publish")).andReturn().getResponse().getStatus());
        assertEquals(409,mvc.perform(post("/api/market/transactions/"+product).with(user(outsiderEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(get("/api/market/transactions/"+transaction).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void hiddenFavoriteCanBeRemovedWithoutExposingListing()throws Exception {
        assertEquals(200,mvc.perform(post("/api/market/favorites/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        db.update("UPDATE market_product SET status='HIDDEN' WHERE id=?",product);
        var mine=mvc.perform(get("/api/market/favorites/my").with(user(buyerEmail).roles("USER"))).andReturn();assertEquals(0,json.readTree(response(mine)).path("data").path("totalElements").asInt());
        assertEquals(404,mvc.perform(get("/api/market/favorites/"+product+"/status").with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
        assertEquals(200,mvc.perform(delete("/api/market/favorites/"+product).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());
    }
    @Test void hiddenStatusListIsScopedToCurrentSeller()throws Exception {
        db.update("UPDATE market_product SET status='HIDDEN' WHERE id=?",product);
        assertEquals(401,mvc.perform(get("/api/market/products/status").param("status","HIDDEN")).andReturn().getResponse().getStatus());
        for(String email:List.of(sellerEmail,buyerEmail)){
            var result=mvc.perform(get("/api/market/products/status").param("status","HIDDEN").with(user(email).roles("USER"))).andReturn();assertEquals(200,result.getResponse().getStatus());assertEquals(email.equals(sellerEmail)?1:0,json.readTree(response(result)).path("data").path("totalElements").asInt());
        }
    }
    @Test void sellerInboxIsPrivateAndScoped()throws Exception {
        assertEquals(401,mvc.perform(get("/api/market/transactions/selling")).andReturn().getResponse().getStatus());
        for(String email:List.of(sellerEmail,buyerEmail)){
            var result=mvc.perform(get("/api/market/transactions/selling").with(user(email).roles("USER"))).andReturn();assertEquals(200,result.getResponse().getStatus());assertEquals(email.equals(sellerEmail)?1:0,json.readTree(response(result)).path("data").path("totalElements").asInt());
        }
    }

    @Test void uploadIsLimitedToSellerAndValidFiles()throws Exception {
        when(uploader.uploadFiles(anyList(),eq("MARKET_PRODUCT"),eq(product))).thenReturn(List.of(com.mypetlog.common.core.other.UploadResult.builder().publicUrl("/synthetic.png").build()));
        var image=new org.springframework.mock.web.MockMultipartFile("files","synthetic.png","image/png",new byte[]{1});
        assertEquals(403,mvc.perform(multipart("/api/market/files/"+product).file(image).with(user(buyerEmail).roles("USER"))).andReturn().getResponse().getStatus());verifyNoInteractions(files);
        assertEquals(200,mvc.perform(multipart("/api/market/files/"+product).file(image).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());verify(files).uploadFiles(eq(product),anyList());verify(uploader).uploadFiles(anyList(),eq("MARKET_PRODUCT"),eq(product));
        assertEquals("/synthetic.png",db.queryForObject("SELECT thumbnail_url FROM market_product WHERE id=?",String.class,product));
    }
    @Test void emptyImageUploadIsRejectedBeforeStorage()throws Exception {
        assertEquals(400,mvc.perform(multipart("/api/market/files/"+product).file(new org.springframework.mock.web.MockMultipartFile("files",new byte[0])).with(user(sellerEmail).roles("USER"))).andReturn().getResponse().getStatus());verifyNoInteractions(files);
    }

    @Test void imageUploadCannotOverwriteNewerTradeState() {
        when(uploader.uploadFiles(anyList(),eq("MARKET_PRODUCT"),eq(product))).thenReturn(List.of(com.mypetlog.common.core.other.UploadResult.builder().publicUrl("/synthetic.png").build()));
        tx.executeWithoutResult(s->{
            var stale=em.find(MarketProduct.class,product);assertEquals(MarketProduct.Status.ACTIVE,stale.getStatus());
            var independent=new TransactionTemplate(manager);independent.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            independent.executeWithoutResult(otherTx->db.update("UPDATE market_product SET status='RESERVED' WHERE id=?",product));
            files.uploadFiles(product,List.of(new org.springframework.mock.web.MockMultipartFile("files","synthetic.png","image/png",new byte[]{1})));
        });
        productStatus("RESERVED");
        verify(uploader).uploadFiles(anyList(),eq("MARKET_PRODUCT"),eq(product));
    }

}
