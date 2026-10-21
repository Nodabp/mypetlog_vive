package com.mypetlog.entity.support;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "vendor_supports",
        uniqueConstraints = @UniqueConstraint(name = "uq_vendor_supports",
                columnNames = {"vendor_id", "support_id"})
)
public class VendorSupport extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "support_id", nullable = false)
    private Support support;

    @Column(length = 400)
    private String note;
}