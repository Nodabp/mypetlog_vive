package com.mypetlog.mypetlogapi.config;
import org.springframework.context.annotation.*;
import java.time.Clock;
@Configuration
public class PaymentClockConfiguration {
    @Bean public Clock paymentClock(){return Clock.systemUTC();}
}
