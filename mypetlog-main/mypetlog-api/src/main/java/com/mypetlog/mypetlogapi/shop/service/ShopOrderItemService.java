package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.coupon.ShopCouponIssue;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.discount.ShopOrderDiscount;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;
import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.dto.order.CreateOrderRequest;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderItemDetailDTO;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderResponse;
import tools.jackson.databind.ObjectMapper;
import com.mypetlog.mypetlogapi.shop.util.DiscountCalculator;
import com.mypetlog.mypetlogapi.shop.util.DiscountResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Log4j2
@Service
@RequiredArgsConstructor
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class ShopOrderItemService {
    private final ShopCartItemAPIRepository cartRepo;
    private final ShopOrderAPIRepository orderRepo;
    private final ShopOrderItemAPIRepository orderItemRepo;
    private final ShopProductAPIRepository productRepo;
    private final ShopStockHistoryAPIRepository stockRepo;
    private final ShopCouponIssueAPIRepository couponRepo;
    private final ShopUserCouponService couponService;
    private final ShopPointService pointService;
    private final ShopOrderDiscountRepository orderDiscountRepo;
    private final ShopOrderItemOptionRepository orderItemOptionRepo;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ShopDiscountPolicyAPIRepository discountPolicyRepo;
    private final ShopDiscountPolicyProductsRepository discountPolicyProductRepo;
    private final ShopDiscountPolicyCategoryRepository discountPolicyCategoryRepo;
    private final UsersRepository usersRepository;


    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public ShopOrderResponse createOrderFromCart(Long userid, CreateOrderRequest request) {

        if(request==null || !"KRW".equals(request.getCurrency()) ||
                (request.getUsedPoints()!=null && (request.getUsedPoints()<0 || request.getUsedPoints()>Integer.MAX_VALUE)))
            throw new CustomException(ErrorCode.INVALID_INPUT);

        // 0. 유저 조회
        Users user = usersRepository.findById(userid).orElseThrow(
                () -> new CustomException(ErrorCode.USER_NOT_FOUND));
        // Reserve this coupon before reading the cart; overlapping uses of the same issue serialize here.
        ShopCouponIssue selectedCoupon=request.getCouponId()==null?null:couponService.lockForOrder(userid,request.getCouponId());

        // 1. 장바구니 조회
        List<ShopCartItem> cartItems = cartRepo.findByUsersId(userid);
        if (cartItems.isEmpty()) throw new CustomException(ErrorCode.CART_EMPTY);

        // 2. 재고 확인
        cartItems.forEach(item -> {
            if (item.getProduct() == null || item.getQuantity() > item.getProduct().getStock()) {
                throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);
            }
        });

        // 3. 할인 정책 데이터 로드
        List<ShopDiscountPolicy> allPolicies = discountPolicyRepo.findAll();
        List<ShopDiscountPolicyProduct> productMappings = discountPolicyProductRepo.findAll();
        List<ShopDiscountPolicyCategory> categoryMappings = discountPolicyCategoryRepo.findAll();

        BigDecimal originalAmount = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;

        // 4. 주문 생성 (임시 금액)
        ShopOrder order = ShopOrder.builder()
                .users(user)
                .status(ShopOrder.Status.CREATED)
                .receiverName(request.getReceiverName())
                .receiverPhone(request.getReceiverPhone())
                .shippingAddress(request.getShippingAddress())
                .deliveryMemo(request.getDeliveryMemo())
                .usedPoint(request.getUsedPoints() != null ? request.getUsedPoints() : 0L)
                .build();
        orderRepo.save(order);

        List<ShopOrderItem> orderItems = new ArrayList<>();
        List<ShopOrderDiscount> discountEntities = new ArrayList<>();

        // 5. 주문 아이템 생성 + 할인 적용
        for (ShopCartItem cartItem : cartItems) {
            ShopProduct product = cartItem.getProduct();
            ShopProductOption option = cartItem.getOption();

            DiscountResult dr = DiscountCalculator.calculateDiscount(
                    product.getPrice().getAmount(),
                    product,
                    option,
                    cartItem.getQuantity(),
                    allPolicies,
                    productMappings,
                    categoryMappings
            );

            originalAmount = originalAmount.add(dr.getOriginalPrice());
            totalDiscount = totalDiscount.add(dr.getDiscountAmount() != null ? dr.getDiscountAmount() : BigDecimal.ZERO);

            String optionJson = "{}";
            if (option != null) {
                // Name and price are preserved in ShopOrderItemOption below.
                // Do not serialize the entity/product graph into the 200-character column.
                optionJson = objectMapper.writeValueAsString(Map.of("id", option.getId()));
            }

            ShopOrderItem orderItem = ShopOrderItem.builder()
                    .order(order)
                    .product(product)
                    .unitPrice(new Money(product.getPrice().getAmount().add(option==null?BigDecimal.ZERO:option.getPriceDiff().getAmount()), request.getCurrency()))
                    .quantity(cartItem.getQuantity())
                    .optionJsonSnapshot(optionJson)
                    .build();
            orderItems.add(orderItem);

            // 할인 내역 저장
            if (dr.getDiscountAmount() != null && dr.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                ShopOrderDiscount od = ShopOrderDiscount.builder()
                        .order(order)
                        .orderItem(orderItem)
                        .discountType(ShopOrderDiscount.DiscountType.valueOf(dr.getDiscountSource()))
                        .discountAmount(discountInteger(dr.getDiscountAmount()))
                        .priority(1)
                        .build();
                discountEntities.add(od);
            }
        }

        orderItemRepo.saveAll(orderItems);
        orderDiscountRepo.saveAll(discountEntities);

        // 6. 옵션 저장
        IntStream.range(0, cartItems.size()).forEach(i -> {
            ShopCartItem cartItem = cartItems.get(i);
            if (cartItem.getOption() != null) {
                ShopOrderItemOption optionEntity = ShopOrderItemOption.builder()
                        .orderItem(orderItems.get(i))
                        .nameSnapshot(cartItem.getOption().getName())
                        .priceSnapshot(cartItem.getOption().getPriceDiff())
                        .build();
                orderItemOptionRepo.save(optionEntity);
            }
        });

        // 7. 쿠폰 적용
        if (selectedCoupon != null) {
            ShopCouponIssue couponIssue = selectedCoupon;
            BigDecimal couponDiscount = couponService.discountForOrder(couponIssue,originalAmount.subtract(totalDiscount));
            couponIssue.setUsed(true);
            couponIssue.setUsedAt(LocalDateTime.now());
            couponIssue.setOrder(order);
            couponRepo.save(couponIssue);
            order.setCouponIssue(couponIssue);

            totalDiscount = totalDiscount.add(couponDiscount);

            discountEntities.add(ShopOrderDiscount.builder()
                    .order(order)
                    .discountType(ShopOrderDiscount.DiscountType.COUPON)
                    .referenceId(couponIssue.getCoupon().getId())
                    .discountAmount(discountInteger(couponDiscount))
                    .priority(2)
                    .build());
            orderDiscountRepo.saveAll(discountEntities);
        }

        // 8. 포인트 사용 차감
        if(request.getUsedPoints()!=null && BigDecimal.valueOf(request.getUsedPoints()).compareTo(originalAmount.subtract(totalDiscount))>0)
            throw new CustomException(ErrorCode.INVALID_INPUT);
        if (request.getUsedPoints() != null && request.getUsedPoints() > 0) {
            pointService.usePoint(user.getId(), request.getUsedPoints(), "주문 사용", order);
            totalDiscount = totalDiscount.add(BigDecimal.valueOf(request.getUsedPoints()));

            discountEntities.add(ShopOrderDiscount.builder()
                    .order(order)
                    .discountType(ShopOrderDiscount.DiscountType.POINT)
                    .discountAmount(discountInteger(BigDecimal.valueOf(request.getUsedPoints())))
                    .priority(3)
                    .build());
            orderDiscountRepo.saveAll(discountEntities);
        }

        // 9. 최종 결제 금액 계산
        BigDecimal finalAmount = originalAmount.subtract(totalDiscount);
        if (finalAmount.compareTo(BigDecimal.ZERO) < 0) finalAmount = BigDecimal.ZERO;

        order.setTotalAmount(new Money(finalAmount, request.getCurrency()));
        order.setDiscountAmount(new Money(totalDiscount, request.getCurrency()));
        orderRepo.save(order);

        // Rewards are earned after payment, not while creating an unpaid order.

        // 11. 장바구니 비우기
        cartRepo.deleteAll(cartItems);

        // 12. DTO 반환
        return toDTO(order, orderItems, discountEntities);
    }

    private int discountInteger(BigDecimal amount) {
        try {return amount.intValueExact();}
        catch(ArithmeticException exception){throw new CustomException(ErrorCode.INVALID_INPUT);}
    }

    private ShopOrderResponse toDTO(ShopOrder order,
                                    List<ShopOrderItem> orderItems,
                                    List<ShopOrderDiscount> discounts) {

        // 아이템별 할인 매핑
        Map<Long, List<ShopOrderDiscount>> discountMap = discounts.stream()
                .filter(d -> d.getOrderItem() != null)
                .collect(Collectors.groupingBy(d -> d.getOrderItem().getId()));

        // 아이템 DTO 변환
        List<ShopOrderItemDetailDTO> itemDTOs = orderItems.stream().map(item -> {
            List<ShopOrderDiscount> itemDiscounts = discountMap.getOrDefault(item.getId(), Collections.emptyList());

            BigDecimal totalItemDiscount = itemDiscounts.stream()
                    .map(d -> BigDecimal.valueOf(d.getDiscountAmount()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            String discountType = itemDiscounts.stream()
                    .map(d -> d.getDiscountType().name())
                    .findFirst()
                    .orElse(null);

            String discountSource = itemDiscounts.stream()
                    .map(d -> d.getDiscountType().name())
                    .findFirst()
                    .orElse(null);

            BigDecimal finalPrice = item.getUnitPrice().getAmount()
                    .multiply(BigDecimal.valueOf(item.getQuantity()))
                    .subtract(totalItemDiscount);

            return ShopOrderItemDetailDTO.builder()
                    .productId(item.getProduct().getId())
                    .productName(item.getProduct().getName())
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice().getAmount())
                    .finalPrice(finalPrice)
                    .discountAmount(totalItemDiscount)
                    .discountType(discountType)
                    .discountSource(discountSource)
                    .optionJsonSnapshot(item.getOptionJsonSnapshot())
                    .build();
        }).toList();

        // 응답 DTO 생성
        return ShopOrderResponse.builder()
                .orderId(order.getId())
                .originalAmount(order.getTotalAmount().getAmount().add(order.getDiscountAmount().getAmount()))
                .totalAmount(order.getTotalAmount().getAmount())
                .totalDiscount(order.getDiscountAmount().getAmount())
                .usedPoint(order.getUsedPoint())
                .currency(order.getTotalAmount().getCurrency())
                .status(order.getStatus().name())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .shippingAddress(order.getShippingAddress())
                .deliveryMemo(order.getDeliveryMemo())
                .couponName(order.getCouponIssue() != null ? order.getCouponIssue().getCoupon().getName() : null)
                .items(itemDTOs)
                .build();
    }

    public long calculateTotalAmount(Long orderId) {
        return OrderPaymentAmount.value(orderRepo.findById(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND)));
    }
}
