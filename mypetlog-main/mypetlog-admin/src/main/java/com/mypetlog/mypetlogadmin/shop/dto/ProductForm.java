package com.mypetlog.mypetlogadmin.shop.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Product create/edit form. Stock is set only on create; later changes go through stock adjustment. */
@Getter
@Setter
@NoArgsConstructor
public class ProductForm {
    private String name;
    private String description;
    private Long price;
    private Long categoryId;
    private Long vendorId;
    private boolean active = true;
    private Integer initialStock = 0;
    private List<OptionRow> options = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class OptionRow {
        private Long id;
        private String name;
        private Long priceDiff;
        private boolean active = true;
    }
}
