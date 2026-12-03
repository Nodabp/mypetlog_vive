package com.mypetlog.mypetlogadmin.stats.dto;

import lombok.Data;

import java.time.LocalDate;

/** MyBatis result rows (mutable beans mapped by column name, underscore to camel case). */
public final class StatsRows {
    private StatsRows() {}

    @Data
    public static class Summary {
        private long newMembers;
        private long paidOrders;
        private long paidAmount;
        private long canceledOrders;
        private long marketProducts;
        private long marketCompleted;
        private long boards;
        private long comments;
    }

    @Data
    public static class DailyCount {
        private LocalDate day;
        private long count;
        private long amount;
    }

    @Data
    public static class ProductSales {
        private Long productId;
        private String name;
        private long quantity;
        private long amount;
    }
}
