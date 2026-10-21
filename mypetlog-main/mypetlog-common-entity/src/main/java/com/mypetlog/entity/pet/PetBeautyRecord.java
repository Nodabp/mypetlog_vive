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
@Table(name = "pet_beauty_records")
public class PetBeautyRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private Users author;

    @Column(nullable = false)
    private LocalDate serviceDate;

    @Column(length = 200)
    private String salonName;

    @Column(length = 200)
    private String style; // 컷 스타일

    @Column(length = 4000)
    private String notes;
}
