package com.mypetlog.mypetlogapi.insurance.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.insurance.dto.InsurancePolicyDTO.*;
import com.mypetlog.mypetlogapi.insurance.service.PetInsurancePolicyService;
import com.mypetlog.mypetlogapi.pet.controller.PetOwnership;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user/pets/{petId}/insurance-policies")
@RequiredArgsConstructor
@Tag(name = "Pet Insurance Policy API", description = "보호자가 이미 가입한 펫보험 등록·수정·종료 (보장 공백 계산용, 정보 제공)")
public class PetInsurancePolicyController {
    private final PetInsurancePolicyService service;
    private final PetOwnership ownership;

    @Operation(summary = "등록한 보험 목록", description = "본인 반려동물에 등록한 보험과 선택지(보장 항목, 공시 상품)를 반환합니다.")
    @GetMapping
    public ResponseEntity<ApiResponse<PolicyListDTO>> list(@PathVariable Long petId, Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(service.list(petId)));
    }

    @Operation(summary = "보험 등록", description = "공시 상품을 고르면 보장 항목 기본값이 채워지고, 직접 입력한 보험은 보장 항목을 직접 고릅니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<PolicyDTO>> create(@PathVariable Long petId, @Valid @RequestBody PolicyRequest request,
                                                         Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(petId, request)));
    }

    @Operation(summary = "등록한 보험 수정")
    @PutMapping("/{policyId}")
    public ResponseEntity<ApiResponse<PolicyDTO>> update(@PathVariable Long petId, @PathVariable Long policyId,
                                                         @Valid @RequestBody PolicyRequest request, Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.ok(ApiResponse.success(service.update(petId, policyId, request)));
    }

    @Operation(summary = "보험 종료 처리", description = "종료한 보험은 보장 공백 계산에서 제외됩니다.")
    @PostMapping("/{policyId}/end")
    public ResponseEntity<ApiResponse<PolicyDTO>> end(@PathVariable Long petId, @PathVariable Long policyId,
                                                      Authentication authentication) {
        ownership.requireOwner(authentication, petId);
        return ResponseEntity.ok(ApiResponse.success(service.end(petId, policyId)));
    }
}
