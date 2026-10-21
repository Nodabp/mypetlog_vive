package com.mypetlog.entity.stats;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "statistics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Statistic extends BaseEntity {

    @Column(length = 60, nullable = false)
    private String metric; // "RESERVATION_COUNT","TOP_SERVICE_SCORE"

    @Column(length = 60, nullable = false)
    private String granularity; // "DAILY","WEEKLY","MONTHLY"

    @Column(nullable = false)
    private LocalDate periodStart;

    @Column(length = 120)
    private String dimensionKey;   // "vendorId","serviceId" 등

    @Column(length = 120)
    private String dimensionValue; // "123","HOTEL"

    @Column(nullable = false)
    private Double value; // 집계값
}
