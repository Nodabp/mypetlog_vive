package com.mypetlog.entity.insurance;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "pet_insurance_matches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetInsuranceMatch extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Column(nullable = false)
    private LocalDate matchedDate;
    @Column(length = 400)
    private String reason; // 매칭 사유
}