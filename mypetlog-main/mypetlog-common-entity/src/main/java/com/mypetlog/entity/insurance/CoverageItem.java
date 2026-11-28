package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/** Catalog of coverage items (e.g. PATELLA) that rules and products refer to by code. */
@Entity
@Table(name = "coverage_items",
        uniqueConstraints = @UniqueConstraint(name = "uq_coverage_items_code", columnNames = "code"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoverageItem extends BaseEntity {
    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;
}
