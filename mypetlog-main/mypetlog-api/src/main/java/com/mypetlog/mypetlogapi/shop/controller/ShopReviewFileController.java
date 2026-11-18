package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.entity.shop.ShopReview;
import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopReviewFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/review-files")
@RequiredArgsConstructor
@Tag(name = "ShopReviewFile API", description = "상품 리뷰 파일 관련 API")
public class ShopReviewFileController {

    private final ShopReviewFileService shopReviewFileService;
    private final com.mypetlog.mypetlogapi.shop.security.ShopOwnership ownership;

    @Operation(summary = "리뷰 이미지 업로드",
            description = "리뷰에 이미지를 업로드합니다. FileUpload와 ShopReview 테이블 모두 반영됩니다.")
    @PostMapping(value = "/{reviewId}" , consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ShopReviewDTO> uploadReviewImage(
            @PathVariable Long reviewId,
            @RequestParam MultipartFile file, org.springframework.security.core.Authentication authentication
    ) {
        ownership.review(authentication,reviewId);
        ShopReviewDTO updatedReview = shopReviewFileService.uploadReviewImage(reviewId, file);
        return ApiResponse.success(updatedReview,"리뷰이미지 등록 완료");
    }

    @Operation(summary = "리뷰 이미지 삭제", description = "리뷰에 업로드된 이미지를 삭제합니다. FileUpload와 ShopReview 테이블 모두 반영됩니다.")
    @DeleteMapping("/{reviewId}")
    public ApiResponse<Void> deleteReviewImage(@PathVariable Long reviewId, org.springframework.security.core.Authentication authentication) {
        ownership.review(authentication,reviewId);
        shopReviewFileService.deleteReviewImage(reviewId);
        return ApiResponse.success(null, "리뷰 이미지 삭제 완료");
    }
}
