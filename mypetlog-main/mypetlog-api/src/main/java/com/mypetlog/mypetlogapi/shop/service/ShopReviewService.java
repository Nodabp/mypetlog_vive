package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.user.QUsers;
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
@org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class ShopReviewService {

    private final ShopReviewAPIRepository shopReviewAPIRepository;
    private final ShopOrderItemAPIRepository shopOrderItemAPIRepository;
    private final ShopProductAPIRepository shopProductAPIRepository;
    private final JPAQueryFactory queryFactory;

    private Pageable reviewPageable(SearchRequest request) {
        if(request==null || request.getPage()==null || request.getPage()<1 || request.getSize()==null || request.getSize()<1 || request.getSize()>100)
            throw new CustomException(ErrorCode.INVALID_INPUT);
        return com.mypetlog.mypetlogapi.search.SearchSortPolicy.REVIEW.pageable(request);
    }

    // 사용자 리뷰 조회
    public PageResponse<ShopReviewDTO> getReviewsByUser(Long userId, SearchRequest request) {
        Pageable pageable = reviewPageable(request);

        Page<ShopReviewDTO> pageData = shopReviewAPIRepository.findByOrderItemOrderUsers_Id2(userId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "사용자 리뷰 조회 성공");
    }

    // 상품별 리뷰 조회 + 평균 평점 계산
    public PageResponse<ShopReviewDTO> getReviewsByProduct(Long productId, SearchRequest request) {
        Pageable pageable = reviewPageable(request);
        if(productId==null || productId<=0)throw new CustomException(ErrorCode.INVALID_INPUT);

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

        Pageable pageable = reviewPageable(request);
        if(request.getProductId()==null || request.getProductId()<=0)throw new CustomException(ErrorCode.INVALID_INPUT);

        // 리뷰 리스트 조회
        var query = queryFactory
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
                .limit(pageable.getPageSize());
        com.mypetlog.mypetlogapi.search.SearchSortPolicy.REVIEW.apply(query,pageable.getSort());
        List<SearchReviewDetailDTO> content=query.fetch();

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


    private void validateReview(Integer rating,String content) {
        if(rating==null || rating<1 || rating>5 || content==null || content.isBlank() || content.length()>1000)
            throw new CustomException(ErrorCode.INVALID_INPUT);
    }

    public CreateReviewResDTO addReview(CreateReviewReqDTO dto) {
        validateReview(dto.getRating(),dto.getContent());
        if(dto.getUserId()==null || dto.getUserId()<=0 || dto.getOrderProductId()==null || dto.getOrderProductId()<=0 ||
                (dto.getImageUrl()!=null && !dto.getImageUrl().isBlank()))throw new CustomException(ErrorCode.INVALID_INPUT);
        var candidates=shopOrderItemAPIRepository.findReviewCandidatesForUpdate(dto.getUserId(),dto.getOrderProductId(),ShopOrder.Status.DELIVERED);
        if(candidates.isEmpty())throw new CustomException(ErrorCode.REVIEW_NOT_ELIGIBLE);
        var matchedOrderItem=candidates.stream().filter(item->!shopReviewAPIRepository.existsByOrderItem_Id(item.getId()))
                .findFirst().orElseThrow(()->new CustomException(ErrorCode.DUPLICATE_REVIEW));
        var review=ShopReview.builder().orderItem(matchedOrderItem).rating(dto.getRating()).content(dto.getContent()).build();
        var saved=shopReviewAPIRepository.saveAndFlush(review);
        return CreateReviewResDTO.builder().updateAt(saved.getUpdatedAt()).reviewId(saved.getId()).content(saved.getContent())
                .rating(saved.getRating()).imageUrl(saved.getImageUrl()).build();
    }

    // 리뷰 수정 (본인 검증 + 별점 검증)
    public ShopReviewDTO updateReview(Long reviewId, ShopReviewDTO dto, Long userId) {
        // 별점 범위 확인
        validateReview(dto.getRating(),dto.getContent());

        ShopReview review = shopReviewAPIRepository.findById(reviewId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        // 본인 리뷰 확인
        if (!review.getOrderItem().getOrder().getUsers().getId().equals(userId)) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }
        if(dto.getImageUrl()!=null && !Objects.equals(dto.getImageUrl(),review.getImageUrl()))throw new CustomException(ErrorCode.INVALID_INPUT);

        review.setContent(dto.getContent());
        review.setRating(dto.getRating());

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
            throw new CustomException(ErrorCode.NO_PERMISSION);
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
