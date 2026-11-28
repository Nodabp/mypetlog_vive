package com.mypetlog.mypetlogapi.insurance.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceReviewDTO.*;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceReviewService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Pet Insurance Review API", description = "펫보험 보호자 후기 조회 및 작성 API")
public class InsuranceReviewController {
    private final InsuranceReviewService service;
    private final PetOwnership ownership;

    @Operation(summary = "보험 상품 공개 후기 목록 및 집계 조회",
            description = "공개(VISIBLE) 상태 후기 목록과 평균 별점, 청구 상태별 건수, 보장 항목별 지급 건수를 반환합니다. breedId를 지정하면 같은 품종 기준으로 필터링합니다.")
    @GetMapping("/api/insurance/products/{productId}/reviews")
    public ResponseEntity<ApiResponse<InsuranceReviewListResponseDTO>> listReviews(
            @PathVariable Long productId,
            @RequestParam(required = false) Long breedId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.getProductReviews(productId, breedId, page, size)));
    }

    @Operation(summary = "보험 후기 작성",
            description = "본인 소유 반려동물 기준으로 펫보험 상품 후기를 작성합니다. 작성 시점의 품종과 나이 구간이 스냅샷으로 저장됩니다.")
    @PostMapping("/api/user/pets/{petId}/insurance-reviews")
    public ResponseEntity<ApiResponse<InsuranceReviewItemDTO>> createReview(
            @PathVariable Long petId,
            @Valid @RequestBody CreateInsuranceReviewRequest request,
            Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.createReview(petId, request)));
    }
}
