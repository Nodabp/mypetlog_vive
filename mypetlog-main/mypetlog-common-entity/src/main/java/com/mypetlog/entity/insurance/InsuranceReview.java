package com.mypetlog.entity.insurance;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "insurance_reviews")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InsuranceReview extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Users author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Column(nullable = false)
    private Integer rating; // 1~5
    @Column(length = 2000)
    private String content;
}
