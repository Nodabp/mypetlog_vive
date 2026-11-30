package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.mypetlogapi.config.TossProperties;
import com.sun.net.httpserver.HttpServer;
import net.minidev.json.JSONObject;
import org.junit.jupiter.api.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class PaymentGatewayHttpContractTest {
    HttpServer server;
    PaymentConfirmationGateway gateway;
    final AtomicInteger calls = new AtomicInteger();
    volatile int status = 200;
    volatile String method, path, body, authorization, idempotency;
    @BeforeEach void start() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet(); method=exchange.getRequestMethod(); path=exchange.getRequestURI().getRawPath();
            body=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
            authorization=exchange.getRequestHeaders().getFirst("Authorization");
            idempotency=exchange.getRequestHeaders().getFirst("Idempotency-Key");
            if(status==302)exchange.getResponseHeaders().set("Location","/unexpected");
            byte[] response=(status==200?"{\"status\":\"DONE\",\"totalAmount\":15000}":"{\"code\":\"SYNTHETIC_REJECTED\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(status,response.length);
            try(var output=exchange.getResponseBody()){output.write(response);}finally{exchange.close();}
        });
        server.start();
        var properties=new TossProperties();properties.setSecretKey("nonfunctional-http-contract-fixture");
        gateway=new PaymentConfirmationGateway(properties){
            @Override protected HttpURLConnection openConnection(String route) throws java.io.IOException {
                return (HttpURLConnection)URI.create("http://127.0.0.1:"+server.getAddress().getPort()+route).toURL().openConnection();
            }
        };
    }
    @AfterEach void stop(){if(server!=null)server.stop(0);}
    @Test void sendsApprovalJsonWithBasicAuthenticationAndStableIdempotency() throws Exception {
        var request=new JSONObject();request.put("orderId","synthetic-order");request.put("paymentKey","synthetic-key");request.put("amount",15000);
        var result=gateway.confirm(request);
        assertEquals(200,result.status());assertEquals("DONE",result.body().get("status"));
        assertEquals("POST",method);assertEquals("/v1/payments/confirm",path);
        assertEquals(request.toJSONString(),body);
        assertEquals("Basic "+Base64.getEncoder().encodeToString("nonfunctional-http-contract-fixture:".getBytes(StandardCharsets.UTF_8)),authorization);
        assertEquals(PaymentConfirmationGateway.idempotencyKey("synthetic-order"),idempotency);assertEquals(1,calls.get());
    }
    @Test void lookupEncodesPaymentKeyAsOnePathSegmentAndNeverApproves() throws Exception {
        gateway.lookup("key/with +space");
        assertEquals("GET",method);assertEquals("/v1/payments/key%2Fwith%20%2Bspace",path);
        assertEquals("",body);assertNull(idempotency);assertEquals(1,calls.get());
    }
    @Test void providerRejectionIsReturnedWithoutAutomaticRetry() throws Exception {
        status=400;var result=gateway.lookup("synthetic-key");
        assertEquals(400,result.status());assertEquals("SYNTHETIC_REJECTED",result.body().get("code"));assertEquals(1,calls.get());
    }
    @Test void cancelUsesV1PathWithCallerIdempotencyKeyAndFullAmount() throws Exception {
        var result=gateway.cancel("key/with +space","8b0f1e1e-3c39-4f0a-9d55-6a4f5b1d2c3e","고객 주문 취소");
        assertEquals(200,result.status());assertEquals("POST",method);assertEquals("/v1/payments/key%2Fwith%20%2Bspace/cancel",path);
        assertEquals("8b0f1e1e-3c39-4f0a-9d55-6a4f5b1d2c3e",idempotency);assertTrue(body.contains("cancelReason"));assertFalse(body.contains("cancelAmount"));assertEquals(1,calls.get());
    }
    @Test void cancelRefusalIsReturnedWithoutAutomaticRetry() throws Exception {
        status=400;var result=gateway.cancel("synthetic-key","8b0f1e1e-3c39-4f0a-9d55-6a4f5b1d2c3e","reason");
        assertEquals(400,result.status());assertEquals("SYNTHETIC_REJECTED",result.body().get("code"));assertEquals(1,calls.get());
    }
    @Test void redirectIsNotFollowedWithPaymentCredentials() {
        status=302;assertThrows(Exception.class,()->gateway.lookup("synthetic-key"));assertEquals(1,calls.get());
    }
}
