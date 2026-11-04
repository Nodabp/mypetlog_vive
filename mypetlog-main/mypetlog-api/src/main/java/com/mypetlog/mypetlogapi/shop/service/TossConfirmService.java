package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.*;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.security.ShopOrderIds;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class TossConfirmService {
    private final ShopOrderAPIRepository orders;
    private final ShopPaymentLogRepository payments;
    private final ShopPointService points;
    private final OrderInventory inventory;
    private final PaymentConfirmationGateway gateway;
    private final EntityManager em;

    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public PaymentConfirmationGateway.Result confirmPayment(String key,String providerOrderId,long amount) {
        Long id=ShopOrderIds.parse(providerOrderId);
        if(key==null || key.isBlank() || key.length()>100 || providerOrderId.length()<6 || providerOrderId.length()>64)
            throw new CustomException(ErrorCode.INVALID_INPUT);
        var order=orders.findForCancellation(id).orElseThrow(()->new CustomException(ErrorCode.NOT_FOUND));
        em.refresh(order,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if(OrderPaymentAmount.value(order)!=amount) throw new CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        var previous=payments.findTopByOrderIdOrderByCreatedAtDesc(id);
        if(order.getStatus()==ShopOrder.Status.PAID || order.getStatus()==ShopOrder.Status.PACKING
                || order.getStatus()==ShopOrder.Status.SHIPPED || order.getStatus()==ShopOrder.Status.DELIVERED) {
            var log=previous.orElseThrow(TossConfirmService::review);
            if(!"PAID".equals(log.getStatus()) || !key.equals(log.getPgTransactionId())) throw review();
            try {return success(receipt((JSONObject)new JSONParser().parse(log.getRawPayload()),key,providerOrderId,amount));}
            catch(CustomException exception){throw exception;}
            catch(Exception exception){throw review();}
        }
        if(order.getStatus()!=ShopOrder.Status.CREATED) throw new CustomException(ErrorCode.ORDER_STATE_CONFLICT);
        if(previous.isPresent()) throw review();

        // Reward points are whole units, rounded down, as in the existing policy.
        long reward=amount/20;
        points.prepareOrderReward(order,reward);
        var allocations=inventory.lock(id,true);
        var payload=new JSONObject();payload.put("paymentKey",key);payload.put("orderId",providerOrderId);payload.put("amount",amount);
        final PaymentConfirmationGateway.Result result;
        try {result=gateway.confirm(payload);} catch(Exception exception){throw review();}
        if(result.status()!=200) return result;
        var summary=receipt(result.body(),key,providerOrderId,amount);
        inventory.apply(order,allocations,true);
        if(reward>0) points.earnPoint(order.getUsers().getId(),reward,"결제 포인트 적립",order);
        payments.save(ShopPaymentLog.builder().order(order).method("TOSS").status("PAID")
                .pgTransactionId(key).rawPayload(summary.toJSONString()).build());
        order.setStatus(ShopOrder.Status.PAID);
        em.flush();
        return success(summary);
    }

    private static JSONObject receipt(JSONObject body,String key,String id,long amount) {
        try {
            if(body==null || !key.equals(body.get("paymentKey")) || !id.equals(body.get("orderId"))
                    || !"DONE".equals(body.get("status")) || !"KRW".equals(body.get("currency"))
                    || !(body.get("totalAmount") instanceof Number)
                    || new BigDecimal(body.get("totalAmount").toString()).longValueExact()!=amount) throw review();
            var summary=new JSONObject();summary.put("paymentKey",key);summary.put("orderId",id);
            summary.put("totalAmount",amount);summary.put("currency","KRW");summary.put("status","DONE");
            if(summary.toJSONString().length()>400) throw review();
            return summary;
        } catch(ArithmeticException exception){throw review();}
    }
    private static PaymentConfirmationGateway.Result success(JSONObject summary) {
        var response=new JSONObject();response.putAll(summary);response.put("processed",true);
        return new PaymentConfirmationGateway.Result(200,response);
    }
    private static CustomException review(){return new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
}
