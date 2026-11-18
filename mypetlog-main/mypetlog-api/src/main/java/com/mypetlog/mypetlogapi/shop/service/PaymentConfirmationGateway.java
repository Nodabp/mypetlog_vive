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
        return exchange(connection,request);
    }
    public Result lookup(String paymentKey) throws Exception {
        String segment=java.net.URLEncoder.encode(paymentKey,StandardCharsets.UTF_8).replace("+","%20");
        var connection=openConnection("/v1/payments/"+segment);
        return exchange(connection,null);
    }
    /** Transport seam for loopback contract tests; production destination stays fixed. */
    protected HttpURLConnection openConnection(String path) throws IOException {
        return (HttpURLConnection)URI.create("https://api.tosspayments.com"+path).toURL().openConnection();
    }
    private Result exchange(HttpURLConnection connection,JSONObject request) throws Exception {
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);connection.setReadTimeout(30000);
            connection.setRequestProperty("Authorization","Basic "+Base64.getEncoder().encodeToString((properties.getSecretKey()+":").getBytes(StandardCharsets.UTF_8)));
            connection.setRequestProperty("Content-Type","application/json");
            connection.setRequestMethod(request==null?"GET":"POST");
            if(request!=null){
                connection.setRequestProperty("Idempotency-Key",idempotencyKey(request.get("orderId").toString()));
                connection.setDoOutput(true);
                try(var output=connection.getOutputStream()){output.write(request.toJSONString().getBytes(StandardCharsets.UTF_8));}
            }
            int status=connection.getResponseCode();
            try(var input=status==200?connection.getInputStream():connection.getErrorStream();var reader=new InputStreamReader(input,StandardCharsets.UTF_8)){
                return new Result(status,(JSONObject)new JSONParser().parse(reader));
            }
        } finally {connection.disconnect();}
    }
    public static String idempotencyKey(String orderId) {
        return java.util.UUID.nameUUIDFromBytes(("mypetlog-confirm:"+orderId).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
