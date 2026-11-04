package com.mypetlog.mypetlogapi.shop.service;

import tools.jackson.core.JacksonException;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.coupon.ShopCoupon;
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
import com.mypetlog.mypetlogapi.config.TossProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Log4j2
@Service
@RequiredArgsConstructor
@Transactional
public class ShopOrderItemService {

    private final jakarta.persistence.EntityManager entityManager;


    private final WebClient.Builder webClientBuilder;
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
    private final ShopPaymentLogRepository paymentLogRepo;

    private final TossProperties tossProperties;

    @Transactional
    public ShopOrderResponse createOrderFromCart(Long userid, CreateOrderRequest request) {

        // 0. 유저 조회
        Users user = usersRepository.findById(userid).orElseThrow(
                () -> new CustomException(ErrorCode.USER_NOT_FOUND));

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
                try {
                    optionJson = objectMapper.writeValueAsString(option);
                } catch (JacksonException e) {
                    log.warn("옵션 직렬화 실패: {}", e.getMessage());
                }
            }

            ShopOrderItem orderItem = ShopOrderItem.builder()
                    .order(order)
                    .product(product)
                    .unitPrice(new Money(product.getPrice().getAmount(), request.getCurrency()))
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
                        .discountAmount(dr.getDiscountAmount().intValue())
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
        if (request.getCouponId() != null) {
            ShopCouponIssue couponIssue = couponRepo.findById(request.getCouponId())
                    .orElseThrow(() -> new CustomException(ErrorCode.COUPON_NOT_FOUND));
            couponIssue.setUsed(true);
            couponIssue.setUsedAt(LocalDateTime.now());
            couponIssue.setOrder(order);
            couponRepo.save(couponIssue);
            order.setCouponIssue(couponIssue);

            // 쿠폰 할인액 계산
            BigDecimal couponDiscount = couponIssue.getCoupon().getDiscountType() == ShopCoupon.DiscountType.PERCENT
                    ? originalAmount.multiply(couponIssue.getCoupon().getDiscountValue().getAmount())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                    : couponIssue.getCoupon().getDiscountValue().getAmount();

            totalDiscount = totalDiscount.add(couponDiscount);

            discountEntities.add(ShopOrderDiscount.builder()
                    .order(order)
                    .discountType(ShopOrderDiscount.DiscountType.COUPON)
                    .referenceId(couponIssue.getCoupon().getId())
                    .discountAmount(couponDiscount.intValue())
                    .priority(2)
                    .build());
            orderDiscountRepo.saveAll(discountEntities);
        }

        // 8. 포인트 사용 차감
        if (request.getUsedPoints() != null && request.getUsedPoints() > 0) {
            pointService.usePoint(user.getId(), request.getUsedPoints(), "주문 사용", order);
            totalDiscount = totalDiscount.add(BigDecimal.valueOf(request.getUsedPoints()));

            discountEntities.add(ShopOrderDiscount.builder()
                    .order(order)
                    .discountType(ShopOrderDiscount.DiscountType.POINT)
                    .discountAmount(request.getUsedPoints().intValue())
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

        // 10. 포인트 적립 (예: 결제금액의 5%)
        long earnPoint = finalAmount.multiply(new BigDecimal("0.05")).longValue();
        if (earnPoint > 0) {
            pointService.earnPoint(user.getId(), earnPoint, "주문 적립", order);
        }

        // 11. 장바구니 비우기
        cartRepo.deleteAll(cartItems);

        // 12. DTO 반환
        return toDTO(order, orderItems, discountEntities);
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

    /* 토스 결제 승인 */
    public void approveTossPayment(String paymentKey, Long orderId) {

        WebClient client = webClientBuilder
                .baseUrl("https://api.tosspayments.com/v2")
                .build();

        ShopOrder order = orderRepo.findById(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        String responseBody = client.post()
                .uri("/payments/{paymentKey}", paymentKey)
                .headers(headers -> headers.setBasicAuth(tossProperties.getSecretKey(), ""))
                .bodyValue("{}")
                .retrieve()
                .onStatus(HttpStatusCode::isError, clientResponse ->
                        clientResponse.bodyToMono(String.class)
                                .flatMap(error -> Mono.error(new CustomException(ErrorCode.PAYMENT_FAIL)))
                )
                .bodyToMono(String.class)
                .block(); // 동기 처리

        // 결제 로그 저장
        ShopPaymentLog log = ShopPaymentLog.builder()
                .order(order)
                .method("TOSS")
                .status("PAID")
                .pgTransactionId(paymentKey)
                .rawPayload(responseBody)
                .build();
        paymentLogRepo.save(log);

        // 주문 상태 변경
        order.setStatus(ShopOrder.Status.PAID);
        orderRepo.save(order);

        // 재고 차감
        for (ShopOrderItem item : orderItemRepo.findByOrderId(orderId)) {
            ShopProduct product = item.getProduct();
            product.setStock(product.getStock() - item.getQuantity());
            stockRepo.save(ShopStockHistory.builder()
                    .product(product)
                    .changeQty(-item.getQuantity())
                    .reason("ORDER")
                    .changedBy(order.getUsers())
                    .build());
        }

        // 포인트 적립
        long earnAmount = order.getTotalAmount().getAmount()
                .multiply(new BigDecimal("0.05")).longValue();
        if (earnAmount > 0) {
            pointService.earnPoint(order.getUsers().getId(), earnAmount, "주문 적립", order);
        }
    }

    /* 주문 취소(결제 취소 + 재고/쿠폰/포인트 롤백) */
    @Transactional
    public void cancelOrder(Long orderId) {
        // 1. 주문 조회
        ShopOrder order = orderRepo.findForCancellation(orderId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));
        // Ownership checks/OSIV may already have loaded an older state in this context.
        entityManager.refresh(order);

        if (order.getStatus() == ShopOrder.Status.CANCELED || order.getStatus() == ShopOrder.Status.REFUNDED) {
            return;
        }
        boolean paid = order.getStatus() == ShopOrder.Status.PAID;
        if (!paid && order.getStatus() != ShopOrder.Status.CREATED) {
            throw new CustomException(ErrorCode.ORDER_STATE_CONFLICT);
        }

        ShopPaymentLog paymentLog = null;

        if (paid) {
            // 2. 가장 최신 결제 로그 조회
            paymentLog = paymentLogRepo
                    .findTopByOrderIdOrderByCreatedAtDesc(orderId)
                    .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

            // 3. Toss 결제 취소 요청
            WebClient client = webClientBuilder
                    .baseUrl("https://api.tosspayments.com/v2")
                    .build();

            String responseBody = client.post()
                    .uri("/payments/{paymentKey}/cancel", paymentLog.getPgTransactionId())
                    .headers(headers -> headers.setBasicAuth(tossProperties.getSecretKey(), ""))
                    .bodyValue(Map.of("cancelReason", "주문 취소"))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, clientResponse ->
                            clientResponse.bodyToMono(String.class)
                                    .flatMap(error -> {
                                        log.error("Toss 결제 취소 실패. orderId={}, error={}", orderId, error);
                                        return Mono.error(new CustomException(ErrorCode.PAYMENT_FAIL));
                                    })
                    )
                    .bodyToMono(String.class)
                    .block();

            log.info("Toss 결제 취소 성공. orderId={}, response={}", orderId, responseBody);

            // 4. 환불 로그 저장
            ShopPaymentLog refundLog = ShopPaymentLog.builder()
                    .order(order)
                    .method(paymentLog.getMethod())
                    .status("REFUNDED")
                    .pgTransactionId(paymentLog.getPgTransactionId())
                    .rawPayload(responseBody)
                    .build();
            paymentLogRepo.save(refundLog);
        }

        // 5. 재고 복원
        if (paid) for (ShopOrderItem item : orderItemRepo.findByOrderId(orderId)) {
            ShopProduct product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
            stockRepo.save(ShopStockHistory.builder()
                    .product(product)
                    .changeQty(item.getQuantity())
                    .reason("REFUND")
                    .changedBy(order.getUsers())
                    .build());
        }

        // 6. 쿠폰 롤백
        if (order.getCouponIssue() != null && Boolean.TRUE.equals(order.getCouponIssue().getUsed())) {
            ShopCouponIssue coupon = order.getCouponIssue();
            coupon.setUsed(false);
            coupon.setUsedAt(null);
            coupon.setOrder(null);
            couponRepo.save(coupon);
        }

        // 7. 사용 포인트 롤백
        if (order.getUsedPoint() != null && order.getUsedPoint() > 0) {
            pointService.cancelPoint(order.getUsers().getId(), order.getUsedPoint(), "주문 취소 - 사용 포인트 복원", order);
        }

        // 8. 적립 포인트 회수
        long earnedPoint = paid && order.getTotalAmount() != null
                ? order.getTotalAmount().getAmount().multiply(new BigDecimal("0.05")).longValue()
                : 0L;
        if (earnedPoint > 0) {
            pointService.cancelPoint(order.getUsers().getId(), earnedPoint, "주문 취소 - 적립 포인트 회수", order);
        }

        // 9. 주문 상태 변경
        order.setStatus(paid ? ShopOrder.Status.REFUNDED : ShopOrder.Status.CANCELED);
        orderRepo.save(order);
    }

    public long calculateTotalAmount(Long orderId) {
        List<ShopOrderItem> items = orderItemRepo.findByOrderId(orderId);
        return items.stream()
                .mapToLong(item -> item.getQuantity() * item.getUnitPrice().getAmount().longValue())
                .sum();
    }
}
