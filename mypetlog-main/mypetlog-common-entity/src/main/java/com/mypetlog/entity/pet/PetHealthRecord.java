package com.mypetlog.entity.pet;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "pet_health_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetHealthRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private Users author; // 작성자(수의사/보호자)

    @Column(nullable = false)
    private LocalDate visitDate;

    @Column(length = 200)
    private String clinicName;

    @Column(length = 4000)
    private String diagnosis;

    @Column(length = 4000)
    private String treatment;

    @Column(length = 4000)
    private String prescription;
}
