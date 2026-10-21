package com.mypetlog.entity.insurance;


import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "insurance_products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsuranceProduct extends BaseEntity {
    @Column(length = 150, nullable = false)
    private String name;

    @Column(length = 4000)
    private String coverageDetail;

    @Column(length = 4000)
    private String exclusions;

    @Column(length = 200)
    private String providerName; // 보험사

    @Column(length = 50)
    private String planCode;

    @Column(nullable = false)
    private Boolean active;
}