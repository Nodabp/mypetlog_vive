package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.CreateReviewReqDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.CreateReviewResDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.SearchReviewDetailDTO;
import com.mypetlog.mypetlogapi.shop.dto.review.SearchReviewReqDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopProductFileService;
import com.mypetlog.mypetlogapi.shop.service.ShopReviewFileService;
import com.mypetlog.mypetlogapi.shop.service.ShopReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/shop/reviews")
@RequiredArgsConstructor
@Tag(name = "ShopReview API", description = "상품 리뷰 관련 API")
public class ShopReviewController {

    private final ShopReviewService shopReviewService;
    private final ShopReviewFileService shopReviewFileService;
    private final com.mypetlog.mypetlogapi.shop.security.ShopOwnership ownership;


    @Operation(summary = "사용자 리뷰 조회", description = "해당 사용자가 작성한 리뷰를 페이지 단위로 조회합니다.")
    @GetMapping("/user/{userId}")
    public ApiResponse<PageResponse<ShopReviewDTO>> getUserReviews(
            @PathVariable Long userId,
            SearchRequest request, org.springframework.security.core.Authentication authentication
    ) {
        ownership.user(authentication,userId);
        PageResponse<ShopReviewDTO> response = shopReviewService.getReviewsByUser(userId, request);
        return ApiResponse.success(response);
    }

    @PreAuthorize("permitAll()")
    @Operation(summary = "상품 리뷰 조회", description = "해당 상품의 리뷰를 페이지 단위로 조회하고 평균 평점을 계산합니다.")
    @GetMapping("/product/{productId}")
    public ApiResponse<PageResponse<ShopReviewDTO>> getProductReviews(
            @PathVariable Long productId,
            SearchRequest request
    ) {
        PageResponse<ShopReviewDTO> response = shopReviewService.getReviewsByProduct(productId, request);
        return ApiResponse.success(response);
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "상품 리뷰 조회", description = "해당 상품의 리뷰를 페이지 단위로 조회하고 평균 평점을 계산합니다.")
    @PostMapping("/product/search")
    public ApiResponse<PageResponse<SearchReviewDetailDTO>> getProductReviewsSearch(
            @jakarta.validation.Valid @RequestBody SearchReviewReqDTO dto
    ) {
        PageResponse<SearchReviewDetailDTO> response = shopReviewService.getReviewDetailsByProduct(dto);
        return ApiResponse.success(response);
    }

    @Operation(summary = "리뷰 작성", description = "본인이 구매한 상품에 대해 리뷰를 작성합니다. 별점 1~5, 중복 작성 방지 포함.")
    @PostMapping
    public ApiResponse<CreateReviewResDTO> createReview(
            @jakarta.validation.Valid @RequestBody CreateReviewReqDTO dto, org.springframework.security.core.Authentication authentication
    ) {
        ownership.user(authentication,dto.getUserId());
        CreateReviewResDTO res = shopReviewService.addReview(dto);
        return ApiResponse.success(res,"리뷰 작성이 성공적으로 완료 되었습니다.");
    }

    @Operation(summary = "리뷰 수정", description = "본인이 작성한 리뷰만 수정 가능합니다. 별점 1~5 검증 포함.")
    @PutMapping("/{reviewId}")
    public ApiResponse<ShopReviewDTO> updateReview(
            @PathVariable Long reviewId,
            @jakarta.validation.Valid @RequestBody ShopReviewDTO dto,
            @RequestParam Long userId, org.springframework.security.core.Authentication authentication
    ) {
        ownership.user(authentication,userId);
        ownership.review(authentication,reviewId);
        ShopReviewDTO updated = shopReviewService.updateReview(reviewId, dto, userId);
        return ApiResponse.success(updated,"리뷰 수정에 성공했습니다.");
    }

    @Operation(summary = "리뷰 삭제", description = "본인이 작성한 리뷰만 삭제 가능합니다.")
    @DeleteMapping("/{reviewId}")
    public ApiResponse<Void> deleteReview(
            @PathVariable Long reviewId,
            @RequestParam Long userId, org.springframework.security.core.Authentication authentication
    ) {
        ownership.user(authentication,userId);
        ownership.review(authentication,reviewId);
        shopReviewFileService.deleteReviewImage(reviewId);
        log.info("리뷰 관련 파일 삭제 완료");

        shopReviewService.deleteReview(reviewId, userId);
        log.info("리뷰 삭제완료");



        return ApiResponse.success(null,"리뷰 삭제에 성공했습니다.");
    }
}
