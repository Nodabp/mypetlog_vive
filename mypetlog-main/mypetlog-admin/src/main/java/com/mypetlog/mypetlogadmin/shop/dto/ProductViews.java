package com.mypetlog.mypetlogadmin.shop.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Read models for the admin product screens. */
public final class ProductViews {
    private ProductViews() {}

    public record Row(Long id, String name, String category, String vendor, long price, int stock, boolean active, boolean lowStock) {}

    public record Option(Long id, String name, long priceDiff, boolean active) {}

    public record StockEntry(Long id, LocalDateTime at, int change, String reason, String changedBy) {}

    public record Detail(Long id, String name, String description, String category, String vendor, long price, int stock,
                         boolean active, String thumbnailUrl, List<Option> options, List<StockEntry> stockHistory) {}

    public record Choice(Long id, String name) {}
}
