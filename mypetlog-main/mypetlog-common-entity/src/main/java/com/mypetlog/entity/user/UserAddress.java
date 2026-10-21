package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Address;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_addresses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserAddress extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @Embedded
    private Address address;

    @Column(length = 120, nullable = false)
    private String receiverName;

    @Column(length = 30, nullable = false)
    private String receiverPhone;

    @Column(length = 100)
    private String deliveryMemo;

    @Column(nullable = false)
    private Boolean isDefault; // 기본 배송지 여부
}

