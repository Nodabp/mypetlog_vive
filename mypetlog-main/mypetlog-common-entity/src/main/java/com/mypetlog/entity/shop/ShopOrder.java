package com.mypetlog.entity.shop;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "shop_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShopOrder extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users users;

    @Embedded
    private Money totalAmount;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "discount_amount", precision = 19, scale = 4)),
            @AttributeOverride(name = "currency", column = @Column(name = "discount_currency", length = 3))
    })
    private Money discountAmount;

    @Column
    private Long usedPoint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coupon_issue_id")
    private ShopCouponIssue couponIssue;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Status status;

    @Column(length = 120)
    private String receiverName;

    @Column(length = 30)
    private String receiverPhone;

    @Embedded
    private Address shippingAddress;

    @Column(length = 100)
    private String deliveryMemo;

    @Column(length = 40)
    private String courier;

    @Column(length = 60)
    private String trackingNumber;

    private java.time.LocalDateTime shippedAt;

    private java.time.LocalDateTime deliveredAt;

    public enum Status {CREATED, PAID, PACKING, SHIPPED, DELIVERED, CANCELED, REFUNDED}

}
