package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.coupon.ShopCoupon;
import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopCouponIssueAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopDiscountPolicyAPIRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final EntityManager entityManager;

    private final ShopCouponIssueAPIRepository couponIssueRepository;
    private final ShopDiscountPolicyAPIRepository discountPolicyRepository;

    public List<ShopUserCouponDTO> getAvailableCoupons(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        List<ShopCouponIssue> issues = couponIssueRepository
                .findByUserIdAndUsedFalseAndCoupon_ActiveTrueAndCoupon_ValidFromBeforeAndCoupon_ValidToAfter(userId, now, now);

        return issues.stream().filter(issue -> issue.getDeletedAt()==null && issue.getCoupon().getDeletedAt()==null && issue.getOrder()==null && issue.getUsedAt()==null).map(issue -> ShopUserCouponDTO.builder()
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
        // Coupons must be selected during order creation, when all amounts are recalculated.
        // This legacy endpoint must not reserve a coupon without changing the order total.
        throw new CustomException(ErrorCode.ORDER_STATE_CONFLICT);
    }

    @Transactional
    public ShopCouponIssue lockForOrder(Long userId, Long issueId) {
        if(issueId==null || issueId<=0)throw new CustomException(ErrorCode.INVALID_INPUT);
        var issue=couponIssueRepository.findForUpdate(issueId).orElseThrow(()->new CustomException(ErrorCode.COUPON_NOT_FOUND));
        entityManager.refresh(issue,LockModeType.PESSIMISTIC_WRITE);
        if(!userId.equals(issue.getUser().getId()))throw new CustomException(ErrorCode.NO_PERMISSION);
        var coupon=issue.getCoupon();var now=LocalDateTime.now();
        if(issue.getDeletedAt()!=null || !Boolean.FALSE.equals(issue.getUsed()) || issue.getOrder()!=null || issue.getUsedAt()!=null ||
                coupon.getDeletedAt()!=null || !Boolean.TRUE.equals(coupon.getActive()) ||
                coupon.getValidFrom()==null || coupon.getValidTo()==null || now.isBefore(coupon.getValidFrom()) || !now.isBefore(coupon.getValidTo()))
            throw new CustomException(ErrorCode.COUPON_UNAVAILABLE);
        return issue;
    }

    public BigDecimal discountForOrder(ShopCouponIssue issue, BigDecimal subtotal) {
        var coupon=issue.getCoupon();var money=coupon.getDiscountValue();
        if(subtotal==null || subtotal.signum()<0 || coupon.getMinOrderAmount()==null || coupon.getMinOrderAmount()<0 ||
                subtotal.compareTo(BigDecimal.valueOf(coupon.getMinOrderAmount()))<0 || money==null ||
                money.getAmount()==null || money.getAmount().signum()<=0 || !"KRW".equals(money.getCurrency()) || coupon.getDiscountType()==null)
            throw new CustomException(ErrorCode.INVALID_INPUT);
        var value=money.getAmount();BigDecimal discount;
        if(coupon.getDiscountType()==ShopCoupon.DiscountType.PERCENT) {
            if(value.compareTo(BigDecimal.valueOf(100))>0)throw new CustomException(ErrorCode.INVALID_INPUT);
            discount=subtotal.multiply(value).divide(BigDecimal.valueOf(100),0,RoundingMode.DOWN);
        } else {
            if(value.stripTrailingZeros().scale()>0)throw new CustomException(ErrorCode.INVALID_INPUT);
            discount=value;
        }
        return discount.min(subtotal);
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
