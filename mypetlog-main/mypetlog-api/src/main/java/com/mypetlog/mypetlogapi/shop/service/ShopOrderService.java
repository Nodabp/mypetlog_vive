package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.dto.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.shop.QShopOrder;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.ShopOrderItem;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderItemAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderDTO;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderItemDTO;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderSearchRequest;
import com.querydsl.core.BooleanBuilder;
import com.mypetlog.mypetlogapi.search.SearchSortPolicy;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class ShopOrderService {

    private final ShopOrderAPIRepository orderRepo;
    private final ShopOrderItemAPIRepository orderItemRepo;
    private final JPAQueryFactory queryFactory;

    public ShopOrderDTO getOrder(Long orderId) {
        return toDTO(orderRepo.findById(orderId).orElseThrow(() ->
                new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.NOT_FOUND)));
    }

    /* 사용자 주문 조회 (페이징만) */
    public PageResponse<ShopOrderDTO> getOrdersByUser(Long userId, SearchRequest request) {
        Pageable pageable = SearchSortPolicy.ORDER.pageable(request);

        Page<ShopOrderDTO> pageData = orderRepo.findByUsersId(userId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "사용자 주문 목록 조회 성공");
    }

    /* 주문 검색 (페이징 + 검색) */
    public PageResponse<ShopOrderDTO> searchOrders(Long userId, ShopOrderSearchRequest request) {
        Pageable pageable = SearchSortPolicy.ORDER.pageable(request);

        QShopOrder order = QShopOrder.shopOrder;
        BooleanBuilder builder = new BooleanBuilder();

        // 사용자 ID
        if (userId != null) {
            builder.and(order.users.id.eq(userId));
        }

        // 주문 상태
        if (StringUtils.hasText(request.getStatus())) {
            builder.and(order.status.eq(ShopOrder.Status.valueOf(request.getStatus())));
        }

        // 수령인 이름
        if (StringUtils.hasText(request.getReceiverName())) {
            builder.and(order.receiverName.containsIgnoreCase(request.getReceiverName()));
        }

        // 수령인 전화번호
        if (StringUtils.hasText(request.getReceiverPhone())) {
            builder.and(order.receiverPhone.contains(request.getReceiverPhone()));
        }

        // 생성일
        if (request.getStartCreatedAt() != null) {
            builder.and(order.createdAt.goe(request.getStartCreatedAt()));
        }
        if (request.getEndCreatedAt() != null) {
            builder.and(order.createdAt.loe(request.getEndCreatedAt()));
        }

        // QueryDSL 실행
        JPAQuery<ShopOrder> query = queryFactory
                .selectFrom(order)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize());

        // 정렬 처리
        SearchSortPolicy.ORDER.apply(query, pageable.getSort());

        List<ShopOrderDTO> content = query.fetch().stream()
                .map(this::toDTO)
                .toList();

        long total = Optional.ofNullable(
                queryFactory.select(order.count())
                        .from(order)
                        .where(builder)
                        .fetchOne()
        ).orElse(0L);

        return PaginationUtils.toPageResponse(content, pageable, total, "사용자 주문 검색 성공");
    }


    // 주문 상품과 주문 당시 옵션명 조회
    public List<ShopOrderItemDTO> getOrderItems(Long orderId) {
        List<ShopOrderItem> items = orderItemRepo.findByOrderId(orderId);
        var option = com.mypetlog.entity.shop.QShopOrderItemOption.shopOrderItemOption;
        var names = queryFactory.selectFrom(option).where(option.orderItem.order.id.eq(orderId)).orderBy(option.id.asc()).fetch().stream()
                .collect(Collectors.groupingBy(value -> value.getOrderItem().getId(),
                        Collectors.mapping(com.mypetlog.entity.shop.ShopOrderItemOption::getNameSnapshot, Collectors.joining(", "))));

        return items.stream()
                .map(item -> ShopOrderItemDTO.builder()
                        .productId(item.getProduct().getId())
                        .productName(item.getProduct().getName())
                        .quantity(item.getQuantity())
                        .optionName(names.get(item.getId()))
                        .price(item.getUnitPrice().getAmount())
                        .optionJsonSnapshot(item.getOptionJsonSnapshot()) // 옵션이 없으면 null 가능
                        .build())
                .collect(Collectors.toList());
    }

    // ShopOrder → ShopOrderDTO 변환
    private ShopOrderDTO toDTO(ShopOrder order) {
        List<ShopOrderItemDTO> itemDTOs = getOrderItems(order.getId());

        return ShopOrderDTO.builder()
                .orderId(order.getId())
                .userId(order.getUsers() != null ? order.getUsers().getId() : null)
                .status(order.getStatus().name())
                .totalAmount(order.getTotalAmount() == null ? null : order.getTotalAmount().getAmount())
                .currency(order.getTotalAmount() == null ? null : order.getTotalAmount().getCurrency())
                .createdAt(order.getCreatedAt())
                .receiverName(order.getReceiverName())
                .receiverPhone(order.getReceiverPhone())
                .shippingAddress(order.getShippingAddress())
                .deliveryMemo(order.getDeliveryMemo())
                .courier(order.getCourier())
                .trackingNumber(order.getTrackingNumber())
                .shippedAt(order.getShippedAt())
                .deliveredAt(order.getDeliveredAt())
                .items(itemDTOs)
                .build();
    }
}
