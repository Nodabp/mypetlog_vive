package com.mypetlog.entity.pet;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "pet_types")
public class PetType extends BaseEntity {
    @Column(length = 50, nullable = false)
    private String code; // "DOG","CAT"
    @Column(length = 100, nullable = false)
    private String name;
}
