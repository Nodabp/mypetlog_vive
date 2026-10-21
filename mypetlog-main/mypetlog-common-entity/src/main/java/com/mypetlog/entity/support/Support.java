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
@Table(name = "supports")
public class Support extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private SupportCategory category;

    @Column(length = 120, nullable = false)
    private String name;    // "진료","스케일링","목욕","1박"

    @Column(length = 400)
    private String description;

    @Column(length = 50)
    private String unit; // "회","시간","박"
}
