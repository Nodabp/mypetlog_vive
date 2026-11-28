package com.mypetlog.mypetlogapi.insurance.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.insurance.dto.InsuranceRecommendationDTO;
import com.mypetlog.mypetlogapi.insurance.service.InsuranceRecommendationService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user/pets")
@RequiredArgsConstructor
@Tag(name = "Pet Insurance Recommendation API", description = "정보 제공형 펫보험 추천 (규칙 기반, 가입 권유 아님)")
public class InsuranceRecommendationController {
    private final InsuranceRecommendationService service;
    private final PetOwnership ownership;

    @Operation(summary = "펫보험 추천 정보 조회",
            description = "본인 반려동물의 필요 보장 항목과 공시 자료 기반 후보 상품을 규칙으로 계산해 반환합니다. useHealthHistory=true이면 본인 반려동물의 진료 기록에서 서버가 도출한 태그를 반영합니다(진료 기록 원문은 응답·외부 AI에 포함되지 않음). 가입 권유가 아닌 참고 정보입니다.")
    @GetMapping("/{petId}/insurance-recommendations")
    public ResponseEntity<ApiResponse<InsuranceRecommendationDTO>> recommendations(@PathVariable Long petId,
                                                                                   @RequestParam(defaultValue = "false") boolean useHealthHistory,
                                                                                   Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(service.recommend(petId, useHealthHistory)));
    }
}
