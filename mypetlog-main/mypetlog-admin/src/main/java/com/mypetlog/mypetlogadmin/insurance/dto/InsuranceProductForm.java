package com.mypetlog.mypetlogadmin.insurance.dto;

import com.mypetlog.entity.insurance.TargetSpecies;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 어드민이 제출하는 값만 담는다. 상태(review_status)·감사 값은 받지 않는다. 검증은 서비스에서 한다. */
@Data
public class InsuranceProductForm {
    private String name;
    private String providerName;
    private String planCode;
    private boolean active = true;

    private TargetSpecies targetSpecies;
    private Integer minJoinAgeMonths;
    private Integer maxJoinAgeMonths;
    private Integer renewalLimitAgeYears;
    private BigDecimal monthlyPremiumFrom;
    private String premiumBasis;
    private Integer coverageRatePercent;
    private BigDecimal deductible;
    private Integer waitingPeriodDays;

    private String sourceUrl;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate sourceCheckedAt;

    private List<CoverageLine> coverages = new ArrayList<>();

    /** 보장 항목 카탈로그 한 줄. label·code는 화면 표시용이라 바인딩하지 않는다. */
    @Data
    public static class CoverageLine {
        private Long coverageItemId;
        private boolean selected;
        private BigDecimal limitAmount;
        private String note;
        private String code;
        private String label;
    }
}
