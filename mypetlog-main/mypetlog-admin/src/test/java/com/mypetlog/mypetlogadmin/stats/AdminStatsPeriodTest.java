package com.mypetlog.mypetlogadmin.stats;

import com.mypetlog.mypetlogadmin.stats.service.AdminStatsService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class AdminStatsPeriodTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 3);

    @Test void defaultsToLastThirtyDaysIncludingToday() {
        var p = AdminStatsService.period(null, null, TODAY);
        assertEquals(LocalDate.of(2026, 11, 4), p.from());
        assertEquals(TODAY, p.to());
        assertEquals(30, p.days());
    }

    @Test void singleDayAndMaximumRangeAreAllowed() {
        assertEquals(1, AdminStatsService.period(TODAY, TODAY, TODAY).days());
        assertEquals(366, AdminStatsService.period(TODAY.minusDays(365), TODAY, TODAY).days());
    }

    @Test void reversedOrTooLongRangesAreRejected() {
        assertThrows(ResponseStatusException.class, () -> AdminStatsService.period(TODAY, TODAY.minusDays(1), TODAY));
        assertThrows(ResponseStatusException.class, () -> AdminStatsService.period(TODAY.minusDays(366), TODAY, TODAY));
    }
}
