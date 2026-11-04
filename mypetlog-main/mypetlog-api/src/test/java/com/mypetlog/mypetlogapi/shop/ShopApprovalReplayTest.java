package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.service.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import net.minidev.json.JSONObject;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopApprovalReplayTest {
    @Mock ShopOrderAPIRepository orders;
    @Mock ShopPaymentLogRepository payments;
    @Mock ShopPointService points;
    @Mock OrderInventory inventory;
    @Mock PaymentConfirmationGateway gateway;
    @Mock jakarta.persistence.EntityManager em;
    @InjectMocks TossConfirmService service;
    ShopOrder order;ShopPaymentLog saved;
    String providerId="mypetlog1234567890_22";
    @BeforeEach void fixture() throws Exception {
        var user=Users.builder().build();user.setId(11L);
        order=ShopOrder.builder().users(user).usedPoint(0L).status(ShopOrder.Status.CREATED)
                .totalAmount(new Money(new BigDecimal("150"),"KRW")).build();order.setId(22L);
        when(orders.findForCancellation(22L)).thenReturn(Optional.of(order));
        lenient().when(payments.findTopByOrderIdOrderByCreatedAtDesc(22L)).thenAnswer(call->Optional.ofNullable(saved));
        lenient().when(payments.save(any())).thenAnswer(call->{saved=call.getArgument(0);return saved;});
        lenient().when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(200,receipt()));
    }
    JSONObject receipt(){var body=new JSONObject();body.put("paymentKey","synthetic-key");body.put("orderId",providerId);body.put("status","DONE");body.put("currency","KRW");body.put("totalAmount",150);body.put("privateProviderField","must-not-store");return body;}
    PaymentConfirmationGateway.Result confirm(){return service.confirmPayment("synthetic-key",providerId,150);}
    @Test void repeatedConfirmationDoesNotRepeatEffects() throws Exception {
        assertEquals(200,confirm().status());assertEquals(200,confirm().status());
        verify(gateway,times(1)).confirm(any());verify(inventory,times(1)).apply(eq(order),anyList(),eq(true));
        verify(points,times(1)).earnPoint(11L,7L,"결제 포인트 적립",order);verify(payments,times(1)).save(any());
        assertEquals(ShopOrder.Status.PAID,order.getStatus());assertFalse(saved.getRawPayload().contains("privateProviderField"));
    }
    @Test void mismatchedFinalAmountNeverCallsProvider() {assertThrows(CustomException.class,()->service.confirmPayment("synthetic-key",providerId,200));verifyNoInteractions(gateway,points,inventory);}
    @Test void uncompletedReceiptNeverChangesInventoryOrRewards() throws Exception {
        var body=receipt();body.put("status","WAITING_FOR_DEPOSIT");when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(200,body));
        var error=assertThrows(CustomException.class,this::confirm);assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,error.getErrorCode());
        verify(inventory,never()).apply(any(),anyList(),anyBoolean());verify(points,never()).earnPoint(anyLong(),anyLong(),anyString(),any());assertNull(saved);
    }
    @Test void ambiguousProviderFailureRequiresReview() throws Exception {
        when(gateway.confirm(any())).thenThrow(new java.io.IOException("synthetic-private-provider-error"));
        assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());
        assertEquals(ShopOrder.Status.CREATED,order.getStatus());verify(inventory,never()).apply(any(),anyList(),anyBoolean());assertNull(saved);
    }
    @Test void providerRejectionDoesNotSettle() throws Exception {when(gateway.confirm(any())).thenReturn(new PaymentConfirmationGateway.Result(400,new JSONObject()));assertEquals(400,confirm().status());assertNull(saved);verify(inventory,never()).apply(any(),anyList(),anyBoolean());}
    @Test void canceledOrderCannotBeApproved() {order.setStatus(ShopOrder.Status.CANCELED);assertThrows(CustomException.class,this::confirm);verifyNoInteractions(gateway,points,inventory);}
    @Test void changedKeyCannotReplayCompletedPayment() {confirm();assertThrows(CustomException.class,()->service.confirmPayment("other-key",providerId,150));}
}
