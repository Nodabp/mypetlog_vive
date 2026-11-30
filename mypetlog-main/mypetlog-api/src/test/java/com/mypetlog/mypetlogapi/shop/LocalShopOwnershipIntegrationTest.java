package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.entity.embed.*;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.support.Vendor;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.shop.service.*;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderResponse;
import jakarta.persistence.EntityManager;
import net.minidev.json.JSONObject;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
@Transactional
class LocalShopOwnershipIntegrationTest {
    static {if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated local DB required");}
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
    // Financial execution is deliberately replaced; no external payment or settlement occurs.
    @MockitoBean ShopOrderItemService financial;
    @MockitoBean ShopOrderCancellationService cancellation;
    @MockitoBean TossConfirmService settlement;
    @MockitoBean PaymentConfirmationGateway gateway;
    private Users actor,other;
    private ShopProduct product,second;
    private ShopCartItem ownCart,otherCart;
    private ShopOrder ownOrder,otherOrder;
    private ShopProductOption foreignOption;
    private String privateName;

    @BeforeEach void fixture() throws Exception {
        String suffix=UUID.randomUUID().toString();
        actor=Users.builder().email("shop-"+suffix+"@example.invalid").nickname("Synthetic actor").enabled(true).locked(false).build();
        other=Users.builder().email("shop-other-"+suffix+"@example.invalid").nickname("Synthetic other").enabled(true).locked(false).build();
        em.persist(actor);em.persist(other);
        var vendor=Vendor.builder().name("Synthetic shop "+suffix).type("SHOP").approved(true).build();em.persist(vendor);
        var category=ShopCategory.builder().name("Synthetic category "+suffix).active(true).build();em.persist(category);
        product=ShopProduct.builder().vendor(vendor).category(category).name("Synthetic product "+suffix).price(money()).stock(100).active(true).build();
        second=ShopProduct.builder().vendor(vendor).category(category).name("Synthetic second "+suffix).price(money()).stock(100).active(true).build();
        em.persist(product);em.persist(second);
        foreignOption=ShopProductOption.builder().product(second).name("Synthetic option").priceDiff(money()).stock(100).active(true).build();em.persist(foreignOption);
        ownCart=ShopCartItem.builder().users(actor).product(product).quantity(2).build();
        otherCart=ShopCartItem.builder().users(other).product(product).quantity(3).build();em.persist(ownCart);em.persist(otherCart);
        privateName="PRIVATE_OTHER_"+suffix;
        ownOrder=order(actor,"Synthetic recipient");otherOrder=order(other,privateName);
        for(var order:List.of(ownOrder,otherOrder))em.persist(ShopOrderItem.builder().order(order).product(product).unitPrice(money()).quantity(2).build());
        em.flush();
        when(financial.calculateTotalAmount(anyLong())).thenReturn(200L);
        when(financial.createOrderFromCart(eq(actor.getId()),any())).thenReturn(ShopOrderResponse.builder().orderId(ownOrder.getId()).build());

        var body=new JSONObject();body.put("status","SYNTHETIC");
        body.put("processed",true);
        when(settlement.confirmPayment(anyString(),anyString(),anyLong())).thenReturn(new PaymentConfirmationGateway.Result(200,body));
    }
    private Money money(){return new Money(new BigDecimal("100.0000"),"KRW");}
    private ShopOrder order(Users owner,String recipient){
        var order=ShopOrder.builder().users(owner).status(ShopOrder.Status.CREATED).totalAmount(new Money(new BigDecimal("200"),"KRW"))
                .discountAmount(new Money(BigDecimal.ZERO,"KRW")).usedPoint(0L).receiverName(recipient).receiverPhone("010-0000-0000")
                .shippingAddress(Address.builder().street("Synthetic private street").zipCode("00000").build()).build();em.persist(order);return order;
    }
    private String cartBody(Long userId,Integer quantity){return json.writeValueAsString(Map.of("userId",userId,"productId",product.getId(),"quantity",quantity));}
    private String confirmation(Long id,long amount){return json.writeValueAsString(Map.of("paymentKey","synthetic-payment-key","orderId","mypetlog1234567890_"+id,"amount",String.valueOf(amount),"orderStatus","PAID"));}
    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor actor(){return user(actor.getEmail()).roles("USER");}
    private void otherCartUnchanged(){em.flush();assertEquals(3,em.find(ShopCartItem.class,otherCart.getId()).getQuantity());}

    @Test void anonymousPrivateReadsAreUnauthorized() throws Exception {
        for(String path:List.of("/api/shop/cart/"+actor.getId(),"/api/shop/orders/user/"+actor.getId(),
                "/api/shop/orders/user/"+actor.getId()+"/search","/api/shop/orders/"+ownOrder.getId()+"/items","/api/payment/"+ownOrder.getId()+"/amount"))
            mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));
        verifyNoInteractions(financial,settlement,gateway);
    }
    @Test void anonymousMutationsAreUnauthorized() throws Exception {
        mvc.perform(post("/api/shop/cart/add").contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),1))).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/shop/cart").contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),1))).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/shop/cart/remove").param("cartId",ownCart.getId().toString())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/order/items/create").param("userId",actor.getId().toString()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/order/items/"+ownOrder.getId()+"/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payment/confirm").contentType(MediaType.APPLICATION_JSON).content(confirmation(ownOrder.getId(),200))).andExpect(status().isUnauthorized());
        verifyNoInteractions(financial,settlement,gateway);otherCartUnchanged();
    }
    @Test void ownCartReadDoesNotIncludeOtherCart() throws Exception {
        mvc.perform(get("/api/shop/cart/"+actor.getId()).with(actor())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(ownCart.getId()));
        mvc.perform(get("/api/shop/cart/"+other.getId()).with(actor())).andExpect(status().isForbidden());
    }
    @Test void ownOrdersAndItemsRemainReadable() throws Exception {
        for(String path:List.of("/api/shop/orders/user/"+actor.getId(),"/api/shop/orders/user/"+actor.getId()+"/search"))
            mvc.perform(get(path).with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$.data.content.length()").value(1))
                    .andExpect(jsonPath("$.data.content[0].orderId").value(ownOrder.getId())).andExpect(content().string(not(containsString(privateName))));
        mvc.perform(get("/api/shop/orders/"+ownOrder.getId()+"/items").with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$[0].quantity").value(2));
        mvc.perform(get("/api/payment/"+ownOrder.getId()+"/amount").with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$.totalAmount").value(200));
    }
    @Test void orderDetailUsesStoredFinalAmountAndOptionNameWithoutApprovingPayment() throws Exception {
        ownOrder.setTotalAmount(new Money(new BigDecimal("69"),"KRW"));
        var item=em.createQuery("select i from ShopOrderItem i where i.order.id=:id",ShopOrderItem.class).setParameter("id",ownOrder.getId()).getSingleResult();
        em.persist(ShopOrderItemOption.builder().orderItem(item).nameSnapshot("Original option M").priceSnapshot(money()).build());
        em.flush();em.clear();
        mvc.perform(get("/api/shop/orders/"+ownOrder.getId()).with(actor())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmount").value(69)).andExpect(jsonPath("$.data.currency").value("KRW"))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty()).andExpect(jsonPath("$.data.items[0].optionName").value("Original option M"))
                .andExpect(jsonPath("$.data.status").value("CREATED"));
        mvc.perform(get("/api/shop/orders/user/"+actor.getId()).with(actor())).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].totalAmount").value(69));
        verifyNoInteractions(financial,settlement,gateway);
    }
    @Test void orderDetailRejectsAnonymousForeignUnknownAndInvalidIds() throws Exception {
        mvc.perform(get("/api/shop/orders/"+ownOrder.getId())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shop/orders/"+otherOrder.getId()).with(actor())).andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString(privateName))));
        mvc.perform(get("/api/shop/orders/9223372036854775807").with(actor())).andExpect(status().isNotFound());
        mvc.perform(get("/api/shop/orders/0").with(actor())).andExpect(status().isBadRequest());
        verifyNoInteractions(financial,settlement,gateway);
    }
    @Test void otherOrderPersonalDataAndAmountAreForbidden() throws Exception {
        for(String path:List.of("/api/shop/orders/user/"+other.getId(),"/api/shop/orders/user/"+other.getId()+"/search",
                "/api/shop/orders/"+otherOrder.getId()+"/items","/api/payment/"+otherOrder.getId()+"/amount"))
            mvc.perform(get(path).with(actor())).andExpect(status().isForbidden()).andExpect(content().string(not(containsString(privateName))));
        verifyNoInteractions(financial,settlement,gateway);
    }
    @Test void forgedCartUserCannotAddOrModify() throws Exception {
        mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(other.getId(),8))).andExpect(status().isForbidden());
        mvc.perform(put("/api/shop/cart").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(other.getId(),8))).andExpect(status().isForbidden());
        otherCartUnchanged();
    }
    @Test void otherUserAndResourceDeletionAreForbidden() throws Exception {
        mvc.perform(delete("/api/shop/cart/"+other.getId()+"/remove").with(actor())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/shop/cart/"+other.getId()+"/remove").with(actor()).param("productId",product.getId().toString())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/shop/cart/remove").with(actor()).param("cartId",otherCart.getId().toString())).andExpect(status().isForbidden());
        otherCartUnchanged();
    }
    @Test void ownAddModifyAndProductRemovalRoundTrip() throws Exception {
        mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),3)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.quantity").value(5));
        mvc.perform(put("/api/shop/cart").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),4)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.quantity").value(4));
        mvc.perform(delete("/api/shop/cart/"+actor.getId()+"/remove").with(actor()).param("productId",product.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(0));
        otherCartUnchanged();
    }
    @Test void ownSingleDeletionAndClearDoNotTouchOthers() throws Exception {
        mvc.perform(delete("/api/shop/cart/remove").with(actor()).param("cartId",ownCart.getId().toString())).andExpect(status().isOk());
        mvc.perform(delete("/api/shop/cart/remove").with(actor()).param("cartId",ownCart.getId().toString())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/shop/cart/"+actor.getId()+"/remove").with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$.totalQuantity").value(0));
        otherCartUnchanged();
    }
    @Test void invalidQuantityAndMissingBodyFieldsDoNotMutate() throws Exception {
        for(int quantity:List.of(0,-1)) {
            mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),quantity))).andExpect(status().isBadRequest());
            mvc.perform(put("/api/shop/cart").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),quantity))).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isBadRequest());
        mvc.perform(put("/api/shop/cart").with(actor()).contentType(MediaType.APPLICATION_JSON).content("{" )).andExpect(status().isBadRequest());
        assertEquals(2,em.find(ShopCartItem.class,ownCart.getId()).getQuantity());otherCartUnchanged();
    }
    @Test void missingInvalidAndUnknownResourceIdsHaveCorrectStatus() throws Exception {
        mvc.perform(delete("/api/shop/cart/remove").with(actor())).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/shop/cart/remove").with(actor()).param("cartId","-1")).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/shop/cart/remove").with(actor()).param("cartId",Long.toString(Long.MAX_VALUE))).andExpect(status().isNotFound());
        mvc.perform(get("/api/shop/orders/"+Long.MAX_VALUE+"/items").with(actor())).andExpect(status().isNotFound());
        mvc.perform(get("/api/payment/"+Long.MAX_VALUE+"/amount").with(actor())).andExpect(status().isNotFound());
    }
    @Test void foreignOptionIsRejectedEvenForOwnedCart() throws Exception {
        for(boolean activeOptionExists:List.of(false,true)) {
            if(activeOptionExists){em.persist(ShopProductOption.builder().product(product).name("Own option").priceDiff(money()).stock(100).active(true).build());em.flush();}
            var body=json.writeValueAsString(Map.of("userId",actor.getId(),"productId",product.getId(),"quantity",1,"optionId",foreignOption.getId()));
            mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        }
        assertEquals(2,em.find(ShopCartItem.class,ownCart.getId()).getQuantity());
    }
    @Test void correctProductOptionRemainsUsable() throws Exception {
        var body=json.writeValueAsString(Map.of("userId",actor.getId(),"productId",second.getId(),"quantity",1,"optionId",foreignOption.getId()));
        mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.optionId").value(foreignOption.getId()))
                .andExpect(jsonPath("$.data.quantity").value(1));
        otherCartUnchanged();
    }
    @Test void stockLimitAlsoRejectsQuantityOverflow() throws Exception {
        for(int quantity:List.of(101,Integer.MAX_VALUE))
            mvc.perform(post("/api/shop/cart/add").with(actor()).contentType(MediaType.APPLICATION_JSON).content(cartBody(actor.getId(),quantity))).andExpect(status().isBadRequest());
        assertEquals(2,em.find(ShopCartItem.class,ownCart.getId()).getQuantity());
    }
    @Test void orderCreationAndCancelCannotTargetOthers() throws Exception {
        mvc.perform(post("/api/order/items/create").with(actor()).param("userId",other.getId().toString()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/order/items/mypetlog1234567890_"+otherOrder.getId()+"/cancel").with(actor())).andExpect(status().isForbidden());
        verifyNoInteractions(financial,cancellation,settlement,gateway);
        assertEquals(ShopOrder.Status.CREATED,em.find(ShopOrder.class,otherOrder.getId()).getStatus());
    }
    @Test void ownCreationAndCancelDispatchOnlyToOwnId() throws Exception {
        mvc.perform(post("/api/order/items/create").with(actor()).param("userId",actor.getId().toString()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(ownOrder.getId()));
        for(String value:List.of(ownOrder.getId().toString(),"mypetlog1234567890_"+ownOrder.getId()))
            mvc.perform(post("/api/order/items/"+value+"/cancel").with(actor())).andExpect(status().isOk());
        verify(financial).createOrderFromCart(eq(actor.getId()),any());verify(cancellation,times(2)).cancelOrder(ownOrder.getId());
        verifyNoInteractions(gateway,settlement);
    }
    @Test void malformedOrderIdentifiersNeverReachFinancialExecution() throws Exception {
        for(String id:List.of("0","-1","unknown","other_1","1_2","mypetlog1234567890_0","999999999999999999999"))
            mvc.perform(post("/api/order/items/"+id+"/cancel").with(actor())).andExpect(status().isBadRequest());
        verifyNoInteractions(financial,cancellation,gateway,settlement);
    }
    @Test void confirmationRejectsOtherOrderBeforeGateway() throws Exception {
        mvc.perform(post("/api/payment/confirm").with(actor()).contentType(MediaType.APPLICATION_JSON).content(confirmation(otherOrder.getId(),200)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(financial,gateway,settlement);
    }
    @Test void ownedConfirmationDispatchesThroughFakeGatewayOnly() throws Exception {
        mvc.perform(post("/api/payment/confirm").with(actor()).contentType(MediaType.APPLICATION_JSON).content(confirmation(ownOrder.getId(),200)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.processed").value(true));
        verify(settlement).confirmPayment("synthetic-payment-key","mypetlog1234567890_"+ownOrder.getId(),200L);
        verifyNoInteractions(gateway);
    }
    @Test void wrongAmountAndMalformedConfirmationNeverCallGateway() throws Exception {
        mvc.perform(post("/api/payment/confirm").with(actor()).contentType(MediaType.APPLICATION_JSON).content(confirmation(ownOrder.getId(),201))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/payment/confirm").with(actor()).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().isBadRequest());
        verifyNoInteractions(gateway,settlement);
    }
    @Test void providerFailureDoesNotLeakInternalDetails() throws Exception {
        when(settlement.confirmPayment(anyString(),anyString(),anyLong())).thenThrow(new IllegalStateException("synthetic-private-error"));
        mvc.perform(post("/api/payment/confirm").with(actor()).contentType(MediaType.APPLICATION_JSON).content(confirmation(ownOrder.getId(),200)))
                .andExpect(status().isInternalServerError()).andExpect(content().string(not(containsString("synthetic-private-error"))));
        verify(cancellation,never()).cancelOrder(anyLong());verifyNoInteractions(gateway);
    }
    @Test void publicProductCatalogueRemainsPublic() throws Exception {
        mvc.perform(get("/api/shop/products")).andExpect(status().isOk());
    }
    @Test void recoveryEndpointsRequireAuthenticationAndOwnership() throws Exception {
        mvc.perform(get("/api/payment/"+ownOrder.getId()+"/status")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/payment/"+ownOrder.getId()+"/reconcile")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payment/"+otherOrder.getId()+"/status").with(actor())).andExpect(status().isForbidden());
        mvc.perform(post("/api/payment/"+otherOrder.getId()+"/reconcile").with(actor())).andExpect(status().isForbidden());
        verifyNoInteractions(settlement,gateway);
    }
    @Test void ownerCanReadProgressAndRequestReadOnlyProviderReconciliation() throws Exception {
        when(settlement.progress(ownOrder.getId())).thenReturn(new PaymentApprovalLedger.Progress("APPROVAL_REVIEW",false,true,false,"Synthetic review"));
        var result=new JSONObject();result.put("processed",true);
        when(settlement.reconcile(ownOrder.getId())).thenReturn(new PaymentConfirmationGateway.Result(200,result));
        mvc.perform(get("/api/payment/"+ownOrder.getId()+"/status").with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$.canReconcile").value(true));
        mvc.perform(post("/api/payment/mypetlog1234567890_"+ownOrder.getId()+"/reconcile").with(actor())).andExpect(status().isOk()).andExpect(jsonPath("$.processed").value(true));
        verifyNoInteractions(gateway);
    }
    @Test void realLoginJwtAllowsOnlyItsOwnCart() throws Exception {
        String password="Synthetic-shop!"+UUID.randomUUID();
        actor.setPasswordHash(encoder.encode(password));
        var role=com.mypetlog.entity.user.Role.builder().code("SHOP_IT_"+UUID.randomUUID()).name("Synthetic JWT role").build();em.persist(role);
        em.persist(com.mypetlog.entity.user.UserRole.builder().users(actor).role(role).build());em.flush();
        var login=mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",actor.getEmail(),"password",password))))
                .andExpect(status().isOk()).andReturn();
        String token=json.readTree(login.getResponse().getContentAsString()).path("data").path("accessToken").asText();
        assertFalse(token.isBlank(),"Login must issue an access token");
        mvc.perform(get("/api/shop/cart/"+actor.getId()).header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(ownCart.getId()));
        mvc.perform(get("/api/shop/cart/"+other.getId()).header("Authorization","Bearer "+token))
                .andExpect(status().isForbidden());
    }
}
