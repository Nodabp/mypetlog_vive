package com.mypetlog.mypetlogapi.shop;
import com.mypetlog.common.core.error.*;
import com.mypetlog.mypetlogapi.shop.service.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import net.minidev.json.JSONObject;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@ExtendWith(MockitoExtension.class)
class ShopApprovalReplayTest {
    @Mock PaymentApprovalLedger ledger;
    @Mock PaymentConfirmationGateway gateway;
    @Spy TossCallGuard guard=new TossCallGuard();
    @InjectMocks TossConfirmService service;
    ApprovalAttempt ticket=new ApprovalAttempt(1L,22L,"synthetic-key","mypetlog1234567890_22",150,11,0,"f".repeat(64),"e65bf4c3-1207-48d1-846a-83eaf027a05b",9999999999999L);
    PaymentConfirmationGateway.Result paid=PaymentReceipt.paid("synthetic-key","mypetlog1234567890_22",150);
    @BeforeEach void fixture(){lenient().when(ledger.begin(ticket.key(),ticket.providerId(),150)).thenReturn(new PaymentApprovalLedger.Decision(ticket,null,null));lenient().when(ledger.canDispatch(ticket)).thenReturn(true);}
    PaymentConfirmationGateway.Result confirm(){return service.confirmPayment(ticket.key(),ticket.providerId(),150);}
    @Test void durablePreparationPrecedesProviderAndSettlement() throws Exception {
        when(gateway.confirm(any())).thenReturn(paid);when(ledger.settle(ticket,paid.body())).thenReturn(paid);assertEquals(200,confirm().status());
        var sequence=inOrder(ledger,gateway);sequence.verify(ledger).begin(ticket.key(),ticket.providerId(),150);sequence.verify(ledger).canDispatch(ticket);sequence.verify(gateway).confirm(any());sequence.verify(ledger).settle(ticket,paid.body());
    }
    @Test void cachedApprovalNeverCallsProvider(){when(ledger.begin(anyString(),anyString(),anyLong())).thenReturn(new PaymentApprovalLedger.Decision(null,paid,null));assertEquals(200,confirm().status());verifyNoInteractions(gateway);}
    @Test void pendingAttemptNeverCallsProvider(){when(ledger.begin(anyString(),anyString(),anyLong())).thenReturn(new PaymentApprovalLedger.Decision(null,null,ErrorCode.PAYMENT_PROCESSING));assertEquals(ErrorCode.PAYMENT_PROCESSING,assertThrows(CustomException.class,this::confirm).getErrorCode());verifyNoInteractions(gateway);}
    @Test void expiredOrReplacedClaimCannotDispatch(){when(ledger.canDispatch(ticket)).thenReturn(false);assertThrows(CustomException.class,this::confirm);verifyNoInteractions(gateway);verify(ledger).markReview(ticket);}
    @Test void providerTimeoutMarksReview() throws Exception {when(gateway.confirm(any())).thenThrow(new java.io.IOException("synthetic-private"));assertThrows(CustomException.class,this::confirm);verify(ledger).markReview(ticket);}
    @Test void localSettlementFailureMarksReviewAfterRollback() throws Exception {when(gateway.confirm(any())).thenReturn(paid);when(ledger.settle(ticket,paid.body())).thenThrow(new IllegalStateException("synthetic-local"));assertThrows(CustomException.class,this::confirm);verify(ledger).markReview(ticket);}
    @Test void reviewMarkerFailureStillReturnsReviewWithOriginalAttemptRetained() throws Exception {when(gateway.confirm(any())).thenThrow(new java.io.IOException());doThrow(new IllegalStateException("DB unavailable")).when(ledger).markReview(ticket);assertEquals(ErrorCode.PAYMENT_REVIEW_REQUIRED,assertThrows(CustomException.class,this::confirm).getErrorCode());}
    @Test void lookupReconciliationNeverCallsApproval() throws Exception {
        when(ledger.claimReconciliation(22L)).thenReturn(new PaymentApprovalLedger.Decision(ticket,null,null));when(gateway.lookup(ticket.key())).thenReturn(paid);when(ledger.settle(ticket,paid.body())).thenReturn(paid);
        assertEquals(200,service.reconcile(22L).status());verify(gateway,never()).confirm(any());
    }
    @Test void missingProviderPaymentIsNotProofOfDecline() throws Exception {when(ledger.claimReconciliation(22L)).thenReturn(new PaymentApprovalLedger.Decision(ticket,null,null));when(gateway.lookup(ticket.key())).thenReturn(new PaymentConfirmationGateway.Result(404,new JSONObject()));assertThrows(CustomException.class,()->service.reconcile(22L));verify(ledger,never()).decline(any(),any());verify(ledger).markReview(ticket);}
    @Test void terminalProviderStateUsesDeclineTransaction() throws Exception {var body=new JSONObject();body.put("status","ABORTED");when(ledger.claimReconciliation(22L)).thenReturn(new PaymentApprovalLedger.Decision(ticket,null,null));when(gateway.lookup(ticket.key())).thenReturn(new PaymentConfirmationGateway.Result(200,body));when(ledger.decline(ticket,body)).thenReturn(new PaymentConfirmationGateway.Result(200,body));service.reconcile(22L);verify(ledger).decline(ticket,body);verify(gateway,never()).confirm(any());}
}
