package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation=Propagation.NOT_SUPPORTED)
public class TossConfirmService {
    private final PaymentApprovalLedger ledger;
    private final PaymentConfirmationGateway gateway;

    public PaymentConfirmationGateway.Result confirmPayment(String key,String providerOrderId,long amount) {
        var decision=ledger.begin(key,providerOrderId,amount);
        if(decision.error()!=null)throw new CustomException(decision.error());
        if(decision.cached()!=null)return decision.cached();
        var ticket=decision.ticket();
        try {
            if(!ledger.canDispatch(ticket))throw review();
            var result=gateway.confirm(ticket.payload());
            if(result.status()==200)return ledger.settle(ticket,result.body());
            mark(ticket);
            if(result.status()>=200 && result.status()<300)throw review();
            return result;
        } catch(Exception exception){mark(ticket);throw review();}
    }

    public PaymentConfirmationGateway.Result reconcile(Long orderId) {
        var decision=ledger.claimReconciliation(orderId);
        if(decision.error()!=null)throw new CustomException(decision.error());
        if(decision.cached()!=null)return decision.cached();
        var ticket=decision.ticket();
        try {
            var result=gateway.lookup(ticket.key());
            if(result.status()!=200)throw review();
            if("DONE".equals(result.body().get("status")))return ledger.settle(ticket,result.body());
            return ledger.decline(ticket,result.body());
        } catch(Exception exception){mark(ticket);throw review();}
    }

    public PaymentApprovalLedger.Progress progress(Long orderId){return ledger.progress(orderId);}
    private void mark(ApprovalAttempt ticket) {
        try {ledger.markReview(ticket);}
        catch(RuntimeException exception){log.warn("Payment review marker unavailable; durable attempt retained. orderId={}, attemptId={}",ticket.orderId(),ticket.id());}
    }
    private static CustomException review(){return new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
}
