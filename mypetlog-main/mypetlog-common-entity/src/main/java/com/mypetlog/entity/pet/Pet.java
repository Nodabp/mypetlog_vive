package com.mypetlog.entity.pet;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "pets")
public class Pet extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private Users owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "breed_id")
    private PetBreed breed;

    @Column(length = 100, nullable = false)
    private String name;

    @Column(nullable = true)
    private LocalDate birthDate;

    @Column(length = 10)
    private String gender; // "M","F","UNK"

    @Column(length = 100)
    private String microchipNumber;

    @Column(length = 255)
    private String notes;

    @Column(length = 255)
    private String photoUrl;
}
