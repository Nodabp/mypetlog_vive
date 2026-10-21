package com.mypetlog.entity.shop.mapped;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

import java.io.Serializable;

// 할인 정책 - 카테고리 매핑
@Entity
@Table(name = "shop_discount_policy_categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopDiscountPolicyCategory {

    @EmbeddedId
    private Id id;

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Id implements Serializable {
        private Long policyId;
        private Long categoryId;
    }
}


