package com.mypetlog.common.core.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonUtilsContractTest {
    public record Dates(LocalDate birthday, LocalDateTime updatedAt) {}
    public record Options(List<Long> optionIds, BigDecimal amount) {}

    @Test
    void storedDatesRemainIsoStringsAndRoundTrip() {
        var value = new Dates(LocalDate.of(2020, 2, 29), LocalDateTime.of(2026, 10, 27, 12, 30, 45));
        var json = JsonUtils.toJson(value);
        assertTrue(json.contains("\"2020-02-29\""));
        assertTrue(json.contains("\"2026-10-27T12:30:45\""));
        assertEquals(value, JsonUtils.fromJson(json, Dates.class));
    }

    @Test
    void optionIdsAndMoneyRetainTheirValues() {
        var value = new Options(List.of(1L, 9007199254740993L), new BigDecimal("1234.5000"));
        assertEquals(value, JsonUtils.fromJson(JsonUtils.toJson(value), Options.class));
    }

    @Test
    void malformedStoredJsonFailsInsteadOfReturningAnEmptyValue() {
        var error = assertThrows(RuntimeException.class, () -> JsonUtils.fromJson("{invalid", Options.class));
        assertNotNull(error.getCause());
    }
}
