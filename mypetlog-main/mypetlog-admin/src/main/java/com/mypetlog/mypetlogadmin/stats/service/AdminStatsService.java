package com.mypetlog.mypetlogadmin.stats.service;

import com.mypetlog.mypetlogadmin.stats.dto.StatsRows;
import com.mypetlog.mypetlogadmin.stats.mapper.AdminStatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Simple admin statistics computed on request from the source tables (no statistics table, no batch).
 * Days follow the server's stored local time; the period is inclusive of both dates on screen.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {
    public static final int DEFAULT_DAYS = 30;
    public static final int MAX_DAYS = 366;
    public static final int TOP_PRODUCTS = 10;

    private final AdminStatsMapper mapper;

    public record Period(LocalDate from, LocalDate to) {
        public long days() {return ChronoUnit.DAYS.between(from, to) + 1;}
    }

    public record Day(LocalDate day, long signups, long paidOrders, long paidAmount) {}

    public record Report(Period period, StatsRows.Summary summary, List<Day> days, long maxSignups, long maxPaidAmount,
                         List<StatsRows.ProductSales> topProducts) {}

    public static Period period(LocalDate from, LocalDate to, LocalDate today) {
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1) : from;
        if (start.isAfter(end)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "시작일이 종료일보다 늦습니다.");
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기간은 최대 " + MAX_DAYS + "일까지 조회할 수 있습니다.");
        return new Period(start, end);
    }

    public Report report(Period period) {
        var from = period.from().atStartOfDay();
        var to = period.to().plusDays(1).atStartOfDay();
        var summary = mapper.summary(from, to);
        Map<LocalDate, StatsRows.DailyCount> signups = byDay(mapper.dailySignups(from, to));
        Map<LocalDate, StatsRows.DailyCount> orders = byDay(mapper.dailyPaidOrders(from, to));
        List<Day> days = new ArrayList<>();
        for (LocalDate d = period.from(); !d.isAfter(period.to()); d = d.plusDays(1)) {
            var s = signups.get(d);
            var o = orders.get(d);
            days.add(new Day(d, s == null ? 0 : s.getCount(), o == null ? 0 : o.getCount(), o == null ? 0 : o.getAmount()));
        }
        long maxSignups = days.stream().mapToLong(Day::signups).max().orElse(0);
        long maxAmount = days.stream().mapToLong(Day::paidAmount).max().orElse(0);
        return new Report(period, summary, days, maxSignups, maxAmount, mapper.topProducts(from, to, TOP_PRODUCTS));
    }

    private static Map<LocalDate, StatsRows.DailyCount> byDay(List<StatsRows.DailyCount> rows) {
        return rows.stream().collect(Collectors.toMap(StatsRows.DailyCount::getDay, Function.identity()));
    }
}
