package com.mypetlog.mypetlogapi.shop.util;

import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class DiscountPolicyCalculator {

    public static Optional<ShopDiscountPolicy> findApplicablePolicy(
            Long productId,
            Long categoryId,
            List<ShopDiscountPolicy> allPolicies,
            List<ShopDiscountPolicyProduct> productMappings,
            List<ShopDiscountPolicyCategory> categoryMappings
    ) {
        LocalDateTime now = LocalDateTime.now();

        // 필터링: 활성 + 기간 내
        List<ShopDiscountPolicy> validPolicies = allPolicies.stream()
                .filter(p -> p.getActive() && now.isAfter(p.getStartAt()) && now.isBefore(p.getEndAt()))
                .toList();

        // 상품 기준
        List<Long> productPolicyIds = productMappings.stream()
                .filter(m -> m.getId().getProductId().equals(productId))
                .map(m -> m.getId().getPolicyId())
                .toList();

        Optional<ShopDiscountPolicy> productPolicy = validPolicies.stream()
                .filter(p -> productPolicyIds.contains(p.getId())).min(Comparator.comparingInt(ShopDiscountPolicy::getPriority));

        if (productPolicy.isPresent()) return productPolicy;

        // 카테고리 기준
        List<Long> categoryPolicyIds = categoryMappings.stream()
                .filter(m -> m.getId().getCategoryId().equals(categoryId))
                .map(m -> m.getId().getPolicyId())
                .toList();

        return validPolicies.stream()
                .filter(p -> categoryPolicyIds.contains(p.getId())).min(Comparator.comparingInt(ShopDiscountPolicy::getPriority));
    }

    public static BigDecimal calculateDiscountAmount(BigDecimal basePrice, ShopDiscountPolicy policy) {
        if (policy.getDiscountType() == ShopDiscountPolicy.DiscountType.PERCENT) {
            return basePrice.multiply(policy.getDiscountValue().getAmount())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else {
            return policy.getDiscountValue().getAmount();
        }
    }


}