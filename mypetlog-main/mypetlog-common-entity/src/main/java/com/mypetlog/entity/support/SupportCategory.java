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
@Table(name = "support_categories")
public class SupportCategory extends BaseEntity {

    @Column(length = 100, nullable = false)
    private String name; // "병원","미용","호텔"

    @Column(length = 255)
    private String description;
}
