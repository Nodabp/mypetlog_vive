package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.ShopPaymentLog;
import com.mypetlog.mypetlogapi.shop.security.ShopOrderIds;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import java.math.BigDecimal;

/** Internal durable metadata; never returned by the payment API. */
public record ApprovalAttempt(Long id,Long orderId,String key,String providerId,long amount,long owner,long used,
                              String inventoryHash,String claim,long leaseUntil) {
    public JSONObject payload(){var value=new JSONObject();value.put("paymentKey",key);value.put("orderId",providerId);value.put("amount",amount);return value;}
    public String store(String providerStatus) {
        var value=new JSONObject();value.put("v",1);value.put("o",providerId);value.put("a",amount);value.put("u",owner);
        value.put("p",used);value.put("h",inventoryHash);value.put("t",claim);value.put("e",leaseUntil);
        if(providerStatus!=null)value.put("s",providerStatus);
        String encoded=value.toJSONString();if(encoded.length()>400)throw review();return encoded;
    }
    public ApprovalAttempt leased(String token,long until){return new ApprovalAttempt(id,orderId,key,providerId,amount,owner,used,inventoryHash,token,until);}
    public static ApprovalAttempt read(ShopPaymentLog log) {
        try {
            var value=(JSONObject)new JSONParser().parse(log.getRawPayload());
            if(number(value.get("v"))!=1)throw review();
            var result=new ApprovalAttempt(log.getId(),log.getOrder().getId(),log.getPgTransactionId(),(String)value.get("o"),
                    number(value.get("a")),number(value.get("u")),number(value.get("p")),(String)value.get("h"),(String)value.get("t"),number(value.get("e")));
            if(!ShopOrderIds.parse(result.providerId()).equals(result.orderId()) || result.providerId().length()<6 || result.providerId().length()>64
                    || result.key()==null || result.key().isBlank() || result.key().length()>100 || result.amount()<=0 || result.owner()<=0 || result.used()<0
                    || result.inventoryHash()==null || !result.inventoryHash().matches("[a-f0-9]{64}") || result.claim()==null
                    || !java.util.UUID.fromString(result.claim()).toString().equals(result.claim()) || result.leaseUntil()<0)throw review();
            return result;
        } catch(Exception exception){throw review();}
    }
    private static long number(Object value){if(!(value instanceof Number))throw review();return new BigDecimal(value.toString()).longValueExact();}
    private static CustomException review(){return new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
}
