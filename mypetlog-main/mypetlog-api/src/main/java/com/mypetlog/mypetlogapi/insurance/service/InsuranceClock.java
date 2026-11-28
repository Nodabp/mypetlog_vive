package com.mypetlog.mypetlogapi.insurance.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Time source of the recommendation feature (Korea time). A dedicated type avoids clashing with the payment Clock bean. */
@Component
public class InsuranceClock {
    private final Clock clock;

    public InsuranceClock() {
        this(Clock.system(ZoneId.of("Asia/Seoul")));
    }

    public InsuranceClock(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }

    public LocalDateTime nowToSeconds() { return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS); }
}
