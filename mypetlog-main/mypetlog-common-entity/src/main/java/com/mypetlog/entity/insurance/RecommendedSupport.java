package com.mypetlog.entity.insurance;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.pet.Pet;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "recommended_supports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendedSupport extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Column(length = 80, nullable = false)
    private String tag;     // "피부","노령견"

    @Column(length = 400)
    private String reason;                  // 추천 사유(요약)

    @Column(length = 255)
    private String targetServiceHint;       // 서비스명/코드 힌트

    @Column(length = 80)
    private String modelVersion;             // 추천 모델 버전
}