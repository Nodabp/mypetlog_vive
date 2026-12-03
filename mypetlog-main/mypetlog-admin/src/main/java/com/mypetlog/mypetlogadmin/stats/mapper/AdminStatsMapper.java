package com.mypetlog.mypetlogadmin.stats.mapper;

import com.mypetlog.mypetlogadmin.stats.dto.StatsRows;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only aggregate queries over the source tables (mapper/stats/AdminStatsMapper.xml).
 * Periods are half-open: {@code from <= created_at < to}. Soft-deleted rows are excluded.
 */
@Mapper
public interface AdminStatsMapper {
    StatsRows.Summary summary(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<StatsRows.DailyCount> dailySignups(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** count = paid orders, amount = paid order total, per order creation day. */
    List<StatsRows.DailyCount> dailyPaidOrders(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<StatsRows.ProductSales> topProducts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("limit") int limit);
}
