package com.mypetlog.mypetlogapi.shop;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.entity.shop.*;
import com.mypetlog.mypetlogapi.shop.service.*;
import net.minidev.json.JSONObject;
import net.minidev.json.parser.JSONParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ApprovalAttemptTest {
    ApprovalAttempt ticket(){return new ApprovalAttempt(1L,22L,"synthetic-key","mypetlog1234567890_22",150,11,20,"a".repeat(64),"e65bf4c3-1207-48d1-846a-83eaf027a05b",123456789L);}
    ShopPaymentLog log(ApprovalAttempt t){var order=ShopOrder.builder().build();order.setId(22L);var log=ShopPaymentLog.builder().order(order).pgTransactionId(t.key()).rawPayload(t.store(null)).build();log.setId(1L);return log;}
    @Test void compactMetadataRoundTripsWithoutEmbeddingPaymentKey(){var t=ticket();assertEquals(t,ApprovalAttempt.read(log(t)));assertFalse(t.store(null).contains(t.key()));}
    @Test void maximumSupportedMetadataFitsExistingColumn(){var t=new ApprovalAttempt(1L,Long.MAX_VALUE,"k".repeat(100),"mypetlog1234567890_"+Long.MAX_VALUE,999999999999999L,Long.MAX_VALUE,Long.MAX_VALUE,"a".repeat(64),ticket().claim(),9999999999999L);assertTrue(t.store("CANCELED").length()<=400);}
    @Test void tamperedOrderOrMalformedMetadataIsRejected() throws Exception {var log=log(ticket());var data=(JSONObject)new JSONParser().parse(log.getRawPayload());data.put("o","mypetlog1234567890_99");log.setRawPayload(data.toJSONString());assertThrows(CustomException.class,()->ApprovalAttempt.read(log));log.setRawPayload("{}");assertThrows(CustomException.class,()->ApprovalAttempt.read(log));}
    @Test void partialCancellationCannotReleaseReservation(){var body=PaymentReceipt.paid(ticket().key(),ticket().providerId(),150).body();body.put("status","PARTIAL_CANCELED");assertThrows(CustomException.class,()->PaymentReceipt.validate(body,ticket().key(),ticket().providerId(),150,java.util.Set.of("ABORTED","EXPIRED","CANCELED")));}
    @Test void canceledReceiptRequiresZeroRemainingBalance(){var body=PaymentReceipt.paid(ticket().key(),ticket().providerId(),150).body();body.put("status","CANCELED");body.put("balanceAmount",1);assertThrows(CustomException.class,()->PaymentReceipt.validate(body,ticket().key(),ticket().providerId(),150,java.util.Set.of("CANCELED")));body.put("balanceAmount",0);assertEquals("CANCELED",PaymentReceipt.validate(body,ticket().key(),ticket().providerId(),150,java.util.Set.of("CANCELED")).get("status"));}
}
