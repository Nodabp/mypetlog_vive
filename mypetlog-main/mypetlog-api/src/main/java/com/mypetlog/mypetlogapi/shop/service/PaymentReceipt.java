package com.mypetlog.mypetlogapi.shop.service;
import com.mypetlog.common.core.error.*;
import net.minidev.json.JSONObject;
import java.math.BigDecimal;
import java.util.Set;
public final class PaymentReceipt {
    private PaymentReceipt(){}
    public static JSONObject validate(JSONObject body,String key,String id,long amount,Set<String> states) {
        try {
            if(body==null || !key.equals(body.get("paymentKey")) || !id.equals(body.get("orderId")) || !"KRW".equals(body.get("currency"))
                    || !states.contains(body.get("status")) || !(body.get("totalAmount") instanceof Number)
                    || new BigDecimal(body.get("totalAmount").toString()).longValueExact()!=amount)throw review();
            if("CANCELED".equals(body.get("status")) && (!(body.get("balanceAmount") instanceof Number)
                    || new BigDecimal(body.get("balanceAmount").toString()).signum()!=0))throw review();
            var summary=new JSONObject();summary.put("paymentKey",key);summary.put("orderId",id);summary.put("totalAmount",amount);
            summary.put("currency","KRW");summary.put("status",body.get("status"));return summary;
        } catch(RuntimeException exception){throw review();}
    }
    public static PaymentConfirmationGateway.Result paid(String key,String id,long amount) {
        var body=new JSONObject();body.put("paymentKey",key);body.put("orderId",id);body.put("totalAmount",amount);
        body.put("currency","KRW");body.put("status","DONE");body.put("processed",true);
        return new PaymentConfirmationGateway.Result(200,body);
    }
    private static CustomException review(){return new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
}
