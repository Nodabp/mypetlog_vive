package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.point.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.service.ShopPointService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopPointRefundTest {
    @Mock ShopPointAPIRepository pointRepo;
    @Mock ShopPointHistoryAPIRepository historyRepo;
    @Mock jakarta.persistence.EntityManager entityManager;
    @InjectMocks ShopPointService service;
    Users user;ShopOrder order;ShopPoint point;
    @BeforeEach void fixture(){
        user=Users.builder().build();user.setId(11L);
        order=ShopOrder.builder().users(user).usedPoint(20L).build();order.setId(22L);
        point=ShopPoint.builder().user(user).balance(80L).build();
        when(pointRepo.findForUpdateByUserId(11L)).thenReturn(Optional.of(point));
    }
    ShopPointHistory entry(ShopPointHistory.Type type,long amount){return ShopPointHistory.builder().user(user).order(order).type(type).amount(amount).build();}
    void ledger(long used,long earned){when(historyRepo.findByOrderId(22L)).thenReturn(List.of(entry(ShopPointHistory.Type.USE,used),entry(ShopPointHistory.Type.EARN,earned)));}
    void rejected(){var error=assertThrows(CustomException.class,()->service.refundOrderPoints(order));assertEquals(ErrorCode.REFUND_REVIEW_REQUIRED,error.getErrorCode());verify(pointRepo,never()).save(any());verify(historyRepo,never()).save(any());}

    @Test void restoresUsageAndSubtractsActualRewards(){ledger(20,30);service.refundOrderPoints(order);assertEquals(70L,point.getBalance());var rows=ArgumentCaptor.forClass(ShopPointHistory.class);verify(historyRepo,times(2)).save(rows.capture());assertEquals(List.of(20L,30L),rows.getAllValues().stream().map(ShopPointHistory::getAmount).toList());assertEquals(List.of(ShopPointHistory.Type.EARN,ShopPointHistory.Type.EXPIRE),rows.getAllValues().stream().map(ShopPointHistory::getType).toList());}
    @Test void insufficientBalanceStopsWithoutMutation(){point.setBalance(0L);ledger(20,30);rejected();assertEquals(0L,point.getBalance());}
    @Test void returningUsedPointsCanCoverRewardRecovery(){point.setBalance(0L);ledger(20,10);service.refundOrderPoints(order);assertEquals(10L,point.getBalance());}
    @Test void usageMismatchNeedsManualReview(){ledger(19,10);rejected();assertEquals(80L,point.getBalance());}
    @Test void priorAdjustmentNeedsManualReview(){when(historyRepo.findByOrderId(22L)).thenReturn(List.of(entry(ShopPointHistory.Type.EXPIRE,10)));rejected();}
    @Test void invalidLedgerOwnershipOrAmountNeedsManualReview(){var invalid=entry(ShopPointHistory.Type.EARN,-1);when(historyRepo.findByOrderId(22L)).thenReturn(List.of(invalid));rejected();}
    @Test void arithmeticOverflowNeedsManualReview(){point.setBalance(Long.MAX_VALUE);ledger(20,10);rejected();assertEquals(Long.MAX_VALUE,point.getBalance());}
}
