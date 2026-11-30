package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.mypetlogapi.config.TossProperties;
import lombok.RequiredArgsConstructor;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import org.springframework.stereotype.Component;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Isolated external boundary so authorization tests never call the payment provider. */
@Component
@RequiredArgsConstructor
public class PaymentConfirmationGateway {
    private final TossProperties properties;
    public record Result(int status, JSONObject body) {}
    public Result confirm(JSONObject request) throws Exception {
        var connection=openConnection("/v1/payments/confirm");
        return exchange(connection,request,idempotencyKey(request.get("orderId").toString()));
    }
    public Result lookup(String paymentKey) throws Exception {
        var connection=openConnection("/v1/payments/"+segment(paymentKey));
        return exchange(connection,null,null);
    }
    /**
     * Full cancel: no cancelAmount. POST /v1/payments/{paymentKey}/cancel with Idempotency-Key
     * (docs.tosspayments.com/reference, 결제 취소; a repeated key returns the first response for 15 days).
     */
    public Result cancel(String paymentKey,String idempotencyKey,String reason) throws Exception {
        if(idempotencyKey==null || idempotencyKey.isBlank() || idempotencyKey.length()>300)throw new IllegalArgumentException("idempotency key");
        var request=new JSONObject();request.put("cancelReason",reason);
        var connection=openConnection("/v1/payments/"+segment(paymentKey)+"/cancel");
        return exchange(connection,request,idempotencyKey);
    }
    /** Transport seam for loopback contract tests; production destination stays fixed. */
    protected HttpURLConnection openConnection(String path) throws IOException {
        return (HttpURLConnection)URI.create("https://api.tosspayments.com"+path).toURL().openConnection();
    }
    private static String segment(String paymentKey){return java.net.URLEncoder.encode(paymentKey,StandardCharsets.UTF_8).replace("+","%20");}
    private Result exchange(HttpURLConnection connection,JSONObject request,String idempotencyKey) throws Exception {
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);connection.setReadTimeout(30000);
            connection.setRequestProperty("Authorization","Basic "+Base64.getEncoder().encodeToString((properties.getSecretKey()+":").getBytes(StandardCharsets.UTF_8)));
            connection.setRequestProperty("Content-Type","application/json");
            connection.setRequestMethod(request==null?"GET":"POST");
            if(request!=null){
                connection.setRequestProperty("Idempotency-Key",idempotencyKey);
                connection.setDoOutput(true);
                try(var output=connection.getOutputStream()){output.write(request.toJSONString().getBytes(StandardCharsets.UTF_8));}
            }
            int status=connection.getResponseCode();
            var input=status==200?connection.getInputStream():connection.getErrorStream();
            // No body (e.g. a redirect, which is never followed): outcome unknown, callers mark review.
            if(input==null)throw new IOException("Unexpected provider response "+status);
            try(input;var reader=new InputStreamReader(input,StandardCharsets.UTF_8)){
                var parsed=new JSONParser().parse(reader);
                return new Result(status,parsed instanceof JSONObject object?object:new JSONObject());
            }
        } finally {connection.disconnect();}
    }
    public static String idempotencyKey(String orderId) {
        return java.util.UUID.nameUUIDFromBytes(("mypetlog-confirm:"+orderId).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
