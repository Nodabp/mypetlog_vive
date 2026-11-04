package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.CustomException;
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
import org.springframework.web.reactive.function.client.WebClient;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopCancellationStateTest {
    @Mock ShopOrderAPIRepository orderRepo;
    @Mock ShopOrderItemAPIRepository orderItemRepo;
    @Mock ShopStockHistoryAPIRepository stockRepo;
    @Mock ShopCouponIssueAPIRepository couponRepo;
    @Mock ShopPointService pointService;
    @Mock WebClient.Builder webClientBuilder;
    @Mock jakarta.persistence.EntityManager entityManager;
    @Mock PaymentApprovalLedger approvals;
    @InjectMocks ShopOrderItemService service;

    private ShopOrder order(ShopOrder.Status status) {
        var user=Users.builder().enabled(true).locked(false).build();user.setId(11L);
        var order=ShopOrder.builder().users(user).status(status).usedPoint(20L)
                .totalAmount(new Money(new BigDecimal("200"),"KRW")).build();order.setId(22L);
        when(orderRepo.findForCancellation(22L)).thenReturn(Optional.of(order));
        return order;
    }

    @Test void unpaidCancellationDoesNotInventStockOrPaymentRewards() {
        var order=order(ShopOrder.Status.CREATED);
        var product=ShopProduct.builder().stock(100).build();
        lenient().when(orderItemRepo.findByOrderId(22L)).thenReturn(List.of(
                ShopOrderItem.builder().order(order).product(product).quantity(2).build()));
        service.cancelOrder(22L);
        assertEquals(100,product.getStock());
        assertEquals(ShopOrder.Status.CANCELED,order.getStatus());
        verify(pointService).refundOrderPoints(order);
        verifyNoMoreInteractions(pointService);
        verifyNoInteractions(stockRepo,webClientBuilder);
    }

    @Test void canceledOrderHasNoFurtherSideEffects() {
        order(ShopOrder.Status.CANCELED);service.cancelOrder(22L);
        verifyNoInteractions(orderItemRepo,stockRepo,couponRepo,pointService,webClientBuilder);
        verify(orderRepo,never()).save(any());
    }

    @Test void refundedOrderHasNoFurtherSideEffects() {
        order(ShopOrder.Status.REFUNDED);service.cancelOrder(22L);
        verifyNoInteractions(orderItemRepo,stockRepo,couponRepo,pointService,webClientBuilder);
        verify(orderRepo,never()).save(any());
    }

    @Test void fulfillmentStatesCannotUseOrdinaryCancellation() {
        for(var status:List.of(ShopOrder.Status.PACKING,ShopOrder.Status.SHIPPED,ShopOrder.Status.DELIVERED)) {
            var order=order(status);
            assertThrows(CustomException.class,()->service.cancelOrder(22L));
            assertEquals(status,order.getStatus());
        }
        verifyNoInteractions(orderItemRepo,stockRepo,couponRepo,pointService,webClientBuilder);
    }

    @Test void pointReviewStopsPaidCancellationBeforeProvider() {
        var order=order(ShopOrder.Status.PAID);
        doThrow(new CustomException(com.mypetlog.common.core.error.ErrorCode.REFUND_REVIEW_REQUIRED))
                .when(pointService).refundOrderPoints(order);
        assertThrows(CustomException.class,()->service.cancelOrder(22L));
        assertEquals(ShopOrder.Status.PAID,order.getStatus());
        verifyNoInteractions(webClientBuilder,orderItemRepo,stockRepo,couponRepo);
    }
}
