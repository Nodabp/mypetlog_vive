package com.mypetlog.mypetlogapi.shop;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.mypetlogapi.shop.service.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class OrderPaymentAmountTest {
    ShopOrder order(String amount,String currency){return ShopOrder.builder().totalAmount(new Money(new BigDecimal(amount),currency)).build();}
    @Test void preservesAmountsAboveIntegerRange(){assertEquals(3000000000L,OrderPaymentAmount.value(order("3000000000.0000","KRW")));}
    @Test void rejectsFractionalNonPositiveAndOutOfRangeAmounts(){for(String value:new String[]{"0","-1","1.1","9223372036854775808"})assertThrows(CustomException.class,()->OrderPaymentAmount.value(order(value,"KRW")));}
    @Test void rejectsMissingAndUnsupportedCurrency(){assertThrows(CustomException.class,()->OrderPaymentAmount.value(ShopOrder.builder().build()));assertThrows(CustomException.class,()->OrderPaymentAmount.value(order("100","USD")));}
    @Test void idempotencyKeyIsStableAndOrderSpecific(){assertEquals(PaymentConfirmationGateway.idempotencyKey("order-a"),PaymentConfirmationGateway.idempotencyKey("order-a"));assertNotEquals(PaymentConfirmationGateway.idempotencyKey("order-a"),PaymentConfirmationGateway.idempotencyKey("order-b"));}
}
