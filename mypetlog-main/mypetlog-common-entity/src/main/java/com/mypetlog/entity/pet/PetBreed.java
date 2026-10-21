package com.mypetlog.entity.pet;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "pet_breeds")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetBreed extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_id", nullable = false)
    private PetType type;

    @Column(length = 100, nullable = false)
    private String name; // 품종명

    @Column(length = 100)
    private String sizeGroup; // "SMALL","MEDIUM","LARGE"
}
