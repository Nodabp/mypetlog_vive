package com.mypetlog.mypetlogapi.shop.util;

import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.shop.ShopProductOption;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

public class DiscountCalculator {

    public static DiscountResult calculateDiscount(
            BigDecimal basePrice,
            ShopProduct product,
            ShopProductOption option,
            int quantity,
            List<ShopDiscountPolicy> allPolicies,
            List<ShopDiscountPolicyProduct> productPolicyMappings,
            List<ShopDiscountPolicyCategory> categoryPolicyMappings
    ) {
        BigDecimal optionPrice = option != null ? option.getPriceDiff().getAmount() : BigDecimal.ZERO;
        BigDecimal combinedPrice = basePrice.add(optionPrice);

        Optional<ShopDiscountPolicy> policyOpt = DiscountPolicyCalculator.findApplicablePolicy(
                product.getId(),
                product.getCategory().getId(),
                allPolicies,
                productPolicyMappings,
                categoryPolicyMappings
        );

        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal discountRate = null;
        String discountType = null;
        String discountSource = null;

        if (policyOpt.isPresent()) {
            ShopDiscountPolicy policy = policyOpt.get();
            discountType = policy.getDiscountType().name(); // "FIXED" or "PERCENT"

            if (policy.getDiscountType() == ShopDiscountPolicy.DiscountType.PERCENT) {
                discountRate = policy.getDiscountValue().getAmount();
                discountAmount = combinedPrice.multiply(discountRate)
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
            } else {
                discountAmount = policy.getDiscountValue().getAmount();
            }

            discountAmount=discountAmount.max(BigDecimal.ZERO).min(combinedPrice).setScale(0,RoundingMode.DOWN);

            boolean isProductPolicy = productPolicyMappings.stream()
                    .anyMatch(m -> m.getId().getProductId().equals(product.getId()) && m.getId().getPolicyId().equals(policy.getId()));
            discountSource = isProductPolicy ? "PRODUCT" : "CATEGORY";
        }

        BigDecimal finalUnitPrice = combinedPrice.subtract(discountAmount);
        BigDecimal totalFinalPrice = finalUnitPrice.multiply(BigDecimal.valueOf(quantity));

        return DiscountResult.builder()
                .originalPrice(combinedPrice.multiply(BigDecimal.valueOf(quantity)))
                .finalPrice(totalFinalPrice)
                .discountAmount(discountAmount.multiply(BigDecimal.valueOf(quantity)))
                .discountRate(discountRate)
                .discountType(discountType)
                .discountSource(discountSource)
                .build();
    }
}
