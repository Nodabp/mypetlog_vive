package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** T1 (prepare) state rules of the cancellation ledger; the provider is never reachable from here. */
@ExtendWith(MockitoExtension.class)
class ShopCancellationStateTest {
    @Mock ShopOrderAPIRepository orderRepo;
    @Mock ShopPaymentCancellationRepository cancellationRepo;
    @Mock ShopPaymentLogRepository paymentRepo;
    @Mock ShopCouponIssueAPIRepository couponRepo;
    @Mock ShopPointService pointService;
    @Mock OrderInventory inventory;
    @Mock PaymentApprovalLedger approvals;
    @Mock jakarta.persistence.EntityManager entityManager;
    @Mock Clock paymentClock;
    @InjectMocks PaymentCancellationLedger ledger;

    private static final ShopPaymentCancellation.Requester CUSTOMER = ShopPaymentCancellation.Requester.CUSTOMER;

    private ShopOrder order(ShopOrder.Status status) {
        var user=Users.builder().enabled(true).locked(false).build();user.setId(11L);
        var order=ShopOrder.builder().users(user).status(status).usedPoint(20L)
                .totalAmount(new Money(new BigDecimal("200"),"KRW")).build();order.setId(22L);
        when(orderRepo.findForCancellation(22L)).thenReturn(Optional.of(order));
        return order;
    }

    private PaymentCancellationLedger.Prepared prepare(ShopPaymentCancellation.Requester requester) {
        return ledger.prepare(22L,requester,null,"synthetic reason",true);
    }

    @Test void unpaidCancellationFinishesLocallyWithoutLedgerRowOrStock() {
        var order=order(ShopOrder.Status.CREATED);
        assertNull(prepare(CUSTOMER).ticket());
        assertEquals(ShopOrder.Status.CANCELED,order.getStatus());
        verify(pointService).refundOrderPoints(order);
        verifyNoMoreInteractions(pointService);
        verify(cancellationRepo,never()).save(any());
        verifyNoInteractions(inventory,paymentRepo);
    }

    @Test void canceledAndRefundedOrdersHaveNoFurtherSideEffects() {
        for(var status:List.of(ShopOrder.Status.CANCELED,ShopOrder.Status.REFUNDED)) {
            order(status);
            assertNull(prepare(CUSTOMER).ticket());
        }
        verifyNoInteractions(cancellationRepo,couponRepo,pointService,inventory,paymentRepo,approvals);
    }

    @Test void customerCannotCancelFulfillmentStates() {
        for(var status:List.of(ShopOrder.Status.PACKING,ShopOrder.Status.SHIPPED,ShopOrder.Status.DELIVERED)) {
            var order=order(status);
            assertEquals(ErrorCode.ORDER_STATE_CONFLICT,assertThrows(CustomException.class,()->prepare(CUSTOMER)).getErrorCode());
            assertEquals(status,order.getStatus());
        }
        verifyNoInteractions(cancellationRepo,couponRepo,pointService,inventory,paymentRepo);
    }

    @Test void adminCannotRefundShippedOrders() {
        for(var status:List.of(ShopOrder.Status.SHIPPED,ShopOrder.Status.DELIVERED)) {
            order(status);
            assertThrows(CustomException.class,()->prepare(ShopPaymentCancellation.Requester.ADMIN));
        }
        verifyNoInteractions(cancellationRepo,pointService,inventory,paymentRepo);
    }

    @Test void pointReviewStopsPaidCancellationBeforeLedgerRow() {
        var order=order(ShopOrder.Status.PAID);
        doThrow(new CustomException(ErrorCode.REFUND_REVIEW_REQUIRED)).when(pointService).verifyOrderPointsRefundable(order);
        assertEquals(ErrorCode.REFUND_REVIEW_REQUIRED,assertThrows(CustomException.class,()->prepare(CUSTOMER)).getErrorCode());
        assertEquals(ShopOrder.Status.PAID,order.getStatus());
        verify(pointService,never()).refundOrderPoints(any());
        verify(cancellationRepo,never()).save(any());
    }

    @Test void openCircuitStopsPaidCancellationBeforeLedgerRow() {
        order(ShopOrder.Status.PAID);
        assertEquals(ErrorCode.PAYMENT_PROVIDER_UNAVAILABLE,
                assertThrows(CustomException.class,()->ledger.prepare(22L,CUSTOMER,null,"synthetic reason",false)).getErrorCode());
        verify(cancellationRepo,never()).save(any());
        verifyNoInteractions(pointService,inventory,paymentRepo);
    }

    @Test void existingCancellationIsNeverStartedTwice() {
        for(var state:Map.of(ShopPaymentCancellation.Status.REVIEW,ErrorCode.CANCELLATION_REVIEW_REQUIRED,
                ShopPaymentCancellation.Status.FAILED,ErrorCode.REFUND_FAILED).entrySet()) {
            order(ShopOrder.Status.PAID);
            when(cancellationRepo.findForUpdateByOrderId(22L)).thenReturn(Optional.of(
                    ShopPaymentCancellation.builder().status(state.getKey()).build()));
            assertEquals(state.getValue(),assertThrows(CustomException.class,()->prepare(CUSTOMER)).getErrorCode());
        }
        verify(cancellationRepo,never()).save(any());
        verifyNoInteractions(pointService,inventory,paymentRepo);
    }
}
