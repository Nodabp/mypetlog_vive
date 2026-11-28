package com.mypetlog.mypetlogadmin.insurance.dto;

import com.mypetlog.entity.insurance.ReviewStatus;

import java.math.BigDecimal;
import java.util.List;

public record InsuranceProductDetail(Long id, InsuranceProductForm form, ReviewStatus status,
                                     long daysSinceChecked, boolean stale,
                                     boolean visibleToCustomers, List<CoverageView> coverages) {
    public record CoverageView(String code, String name, BigDecimal limitAmount, String note) {
    }
}
