package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopCouponIssueAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopDiscountPolicyAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopUserCouponDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopUserDiscountPolicyDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopUserCouponService {

    private final ShopCouponIssueAPIRepository couponIssueRepository;
    private final ShopDiscountPolicyAPIRepository discountPolicyRepository;
    private final ShopOrderAPIRepository shopOrderAPIRepository;

    public List<ShopUserCouponDTO> getAvailableCoupons(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        List<ShopCouponIssue> issues = couponIssueRepository
                .findByUserIdAndUsedFalseAndCoupon_ActiveTrueAndCoupon_ValidFromBeforeAndCoupon_ValidToAfter(userId, now, now);

        return issues.stream().map(issue -> ShopUserCouponDTO.builder()
                .id(issue.getId())
                .name(issue.getCoupon().getName())
                .code(issue.getCoupon().getCode())
                .discountType(issue.getCoupon().getDiscountType().name())
                .discountValue(issue.getCoupon().getDiscountValue())
                .minOrderAmount(issue.getCoupon().getMinOrderAmount())
                .validFrom(issue.getCoupon().getValidFrom())
                .validTo(issue.getCoupon().getValidTo())
                .used(issue.getUsed())
                .build()).collect(Collectors.toList());
    }

    @Transactional
    public void applyCouponToOrder(Long userId, Long couponIssueId, Long orderId) {
        ShopCouponIssue issue = couponIssueRepository.findById(couponIssueId)
                .orElseThrow(() -> new IllegalArgumentException("쿠폰을 찾을 수 없습니다."));

        if(issue.getOrder() != null) throw new IllegalArgumentException("이미 사용된 쿠폰입니다.");

        if (!issue.getUser().getId().equals(userId)) throw new IllegalArgumentException("사용자의 쿠폰이 아닙니다.");

        if (issue.getUsed()) throw new IllegalArgumentException("쿠폰이 이미 사용되었습니다.");


        ShopOrder order = shopOrderAPIRepository.findById(orderId).orElseThrow(
                () -> new CustomException(ErrorCode.NOT_FOUND));

        // 주문에 적용 (실제 주문 엔티티에 discount 처리 로직 필요)
        issue.setUsed(true);
        issue.setUsedAt(LocalDateTime.now());
        issue.setOrder(order); // 주문 엔티티를 실제로 넣어야 함
        couponIssueRepository.save(issue);
    }

    @Transactional
    public void rollbackCoupon(Long couponIssueId) {
        ShopCouponIssue issue = couponIssueRepository.findById(couponIssueId)
                .orElseThrow(() -> new IllegalArgumentException("쿠폰을 찾을 수 없습니다."));

        if(issue.getOrder() == null) {
            return;
        }

        issue.setUsed(false);
        issue.setUsedAt(null);
        issue.setOrder(null);
        couponIssueRepository.save(issue);
    }

    public List<ShopUserDiscountPolicyDTO> getActiveDiscountPolicies() {
        LocalDateTime now = LocalDateTime.now();
        List<ShopDiscountPolicy> policies = discountPolicyRepository
                .findByActiveTrueAndStartAtBeforeAndEndAtAfterOrderByPriorityAsc(now, now);

        return policies.stream().map(p -> ShopUserDiscountPolicyDTO.builder()
                .id(p.getId())
                .name(p.getName())
                .discountType(p.getDiscountType().name())
                .discountValue(p.getDiscountValue())
                .startAt(p.getStartAt())
                .endAt(p.getEndAt())
                .priority(p.getPriority())
                .build()).collect(Collectors.toList());
    }

}
