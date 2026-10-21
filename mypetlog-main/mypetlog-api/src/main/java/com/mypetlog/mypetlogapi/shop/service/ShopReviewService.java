package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.user.QUsers;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopOrderItemAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopReviewAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.CreateReviewReqDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.CreateReviewResDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.SearchReviewDetailDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.SearchReviewReqDTO;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ShopReviewService {

    private final ShopReviewAPIRepository shopReviewAPIRepository;
    private final ShopOrderItemAPIRepository shopOrderItemAPIRepository;
    private final ShopOrderAPIRepository shopOrderAPIRepository;
    private final ShopProductAPIRepository shopProductAPIRepository;
    private final JPAQueryFactory queryFactory;

    // 사용자 리뷰 조회
    public PageResponse<ShopReviewDTO> getReviewsByUser(Long userId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        Page<ShopReviewDTO> pageData = shopReviewAPIRepository.findByOrderItemOrderUsers_Id2(userId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "사용자 리뷰 조회 성공");
    }

    // 상품별 리뷰 조회 + 평균 평점 계산
    public PageResponse<ShopReviewDTO> getReviewsByProduct(Long productId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        ShopProduct product = shopProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        Page<ShopReviewDTO> pageData = shopReviewAPIRepository.findByOrderItemProduct_Id(productId, pageable)
                .map(this::toDTO);

        // 평균 평점 계산
        List<ShopReview> allReviews = shopReviewAPIRepository.findByOrderItemProduct_Id(productId);

        BigDecimal avgRating = allReviews.isEmpty() ? BigDecimal.ZERO :
                allReviews.stream()
                        .map(r -> BigDecimal.valueOf(r.getRating()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(allReviews.size()), 2, RoundingMode.HALF_UP);

        return PaginationUtils.toPageResponse(pageData, "상품 리뷰 조회 성공. 평균 평점: " + avgRating);
    }

    public PageResponse<SearchReviewDetailDTO> getReviewDetailsByProduct(SearchReviewReqDTO request) {
        QShopReview review = QShopReview.shopReview;
        QShopOrderItem item = QShopOrderItem.shopOrderItem;
        QShopOrder order = QShopOrder.shopOrder;
        QUsers user = QUsers.users;

        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc()
        );

        // 리뷰 리스트 조회
        List<SearchReviewDetailDTO> content = queryFactory
                .select(
                        Projections.constructor(SearchReviewDetailDTO.class,
                                Projections.constructor(ShopReviewDTO.class,
                                        review.id,
                                        item.id,
                                        review.rating,
                                        review.content,
                                        review.imageUrl
                                ),
                                user.nickname
                        )
                )
                .from(review)
                .join(review.orderItem, item)
                .join(item.order, order)
                .join(order.users, user)
                .where(
                        item.product.id.eq(request.getProductId()),
                        request.getKeyword() != null && !request.getKeyword().isBlank()
                                ? review.content.containsIgnoreCase(request.getKeyword())
                                .or(user.nickname.containsIgnoreCase(request.getKeyword()))
                                : null
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(review.createdAt.desc())
                .fetch();

        // 총 리뷰 수 조회
        Long total = Optional.ofNullable(
                queryFactory
                        .select(review.count())
                        .from(review)
                        .join(review.orderItem, item)
                        .join(item.order, order)
                        .join(order.users, user)
                        .where(
                                item.product.id.eq(request.getProductId()),
                                request.getKeyword() != null && !request.getKeyword().isBlank()
                                        ? review.content.containsIgnoreCase(request.getKeyword())
                                        .or(user.nickname.containsIgnoreCase(request.getKeyword()))
                                        : null
                        )
                        .fetchOne()
        ).orElse(0L);

        // 평균 평점 계산
        Integer avgRating = content.isEmpty() ? 0 :
                (int) content.stream()
                        .map(dto -> dto.getReview().getRating())
                        .mapToInt(Integer::intValue)
                        .average()
                        .orElse(0.0);

        String message = "" + avgRating;

        return PaginationUtils.toPageResponse(content, pageable, total, message);
    }


    // 리뷰 작성 (중복 작성 방지 + 별점 검증)
    public ShopReviewDTO createReview(ShopReviewDTO dto, Long userId) {

        // 별점 범위 확인
        if (dto.getRating() < 1 || dto.getRating() > 5) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        ShopOrderItem orderItem = shopOrderItemAPIRepository.findById(dto.getOrderItemId())
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        // 본인 주문 여부 확인
        if (!orderItem.getOrder().getUsers().getId().equals(userId)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 중복 리뷰 확인
        if (shopReviewAPIRepository.existsByOrderItem_Id(orderItem.getId())) {
            throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
        }

        ShopReview review = ShopReview.builder()
                .orderItem(orderItem)
                .rating(dto.getRating())
                .content(dto.getContent())
                .imageUrl(dto.getImageUrl())
                .build();

        ShopReview saved = shopReviewAPIRepository.save(review);
        return toDTO(saved);
    }

    public CreateReviewResDTO addReview(CreateReviewReqDTO dto) {

        // 별점 범위 확인
        if (dto.getRating() < 1 || dto.getRating() > 5) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 유저 아이디로 된 주문 내역 검색
        List<ShopOrder> orders = shopOrderAPIRepository.findByUsersId(dto.getUserId());
        if (orders.isEmpty()) {
            throw new CustomException(ErrorCode.NOT_FOUND);
        }

        // 주문 아이템 중 해당 상품이 포함된 아이템 찾기
        ShopOrderItem matchedOrderItem = null;

        for (ShopOrder order : orders) {
            List<ShopOrderItem> orderItems = shopOrderItemAPIRepository.findByOrderId(order.getId());
            for (ShopOrderItem item : orderItems) {
                if (Objects.equals(item.getProduct().getId(), dto.getOrderProductId())) {
                    matchedOrderItem = item;
                    break;
                }
            }
            if (matchedOrderItem != null) break;
        }

        if (matchedOrderItem == null) {
            throw new CustomException(ErrorCode.INVALID_INPUT); // 해당 상품이 본인 주문에 없음
        }

        // 중복 리뷰 확인
        if (shopReviewAPIRepository.existsByOrderItem_Id(matchedOrderItem.getId())) {
            throw new CustomException(ErrorCode.DUPLICATE_REVIEW);
        }

        // 리뷰 생성
        ShopReview review = ShopReview.builder()
                .orderItem(matchedOrderItem)
                .rating(dto.getRating())
                .content(dto.getContent())
                .imageUrl(dto.getImageUrl())
                .build();

        ShopReview saved = shopReviewAPIRepository.save(review);

        return CreateReviewResDTO.builder()
                .updateAt(review.getUpdatedAt())
                .reviewId(saved.getId())
                .content(saved.getContent())
                .rating(saved.getRating())
                .imageUrl(saved.getImageUrl())
                .build();
    }


    // 리뷰 수정 (본인 검증 + 별점 검증)
    public ShopReviewDTO updateReview(Long reviewId, ShopReviewDTO dto, Long userId) {
        // 별점 범위 확인
        if (dto.getRating() < 1 || dto.getRating() > 5) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        ShopReview review = shopReviewAPIRepository.findById(reviewId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        // 본인 리뷰 확인
        if (!review.getOrderItem().getOrder().getUsers().getId().equals(userId)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        review.setImageUrl(dto.getImageUrl());

        ShopReview updated = shopReviewAPIRepository.save(review);
        return toDTO(updated);
    }

    // 리뷰 삭제 (본인 검증)
    public void deleteReview(Long reviewId, Long userId) {
        // 리뷰 아이디가 맞는지 검증
        ShopReview review = shopReviewAPIRepository.findById(reviewId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        // 아이템 검증
        if (!review.getOrderItem().getOrder().getUsers().getId().equals(userId)) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        shopReviewAPIRepository.delete(review);
    }

    private ShopReviewDTO toDTO(ShopReview review) {
        return ShopReviewDTO.builder()
                .reviewId(review.getId())
                .orderItemId(review.getOrderItem().getId())
                .rating(review.getRating())
                .content(review.getContent())
                .imageUrl(review.getImageUrl())
                .build();
    }
}
