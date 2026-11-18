package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.mypetlogapi.member.dto.UserAddressRequest;
import com.mypetlog.mypetlogapi.member.dto.UserAddressResponse;
import com.mypetlog.mypetlogapi.member.service.UserAddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/user/addresses")
@RequiredArgsConstructor
@Tag(name = "UserAddress API", description = "회원 배송지 관리 API")
public class UserAddressController {

    private final UserAddressService userAddressService;
    private final MemberOwnership ownership;

    @GetMapping
    @Operation(summary = "회원 주소 목록 조회", description = "로그인된 회원의 모든 배송지를 조회합니다.")
    public ResponseEntity<List<UserAddressResponse>> getMyAddresses(@RequestParam Long userId, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        return ResponseEntity.ok(userAddressService.getAddresses(userId));
    }

    @GetMapping("/default")
    @Operation(summary = "기본 배송지 조회", description = "로그인된 회원의 기본 배송지를 조회합니다.")
    public ResponseEntity<UserAddressResponse> getDefaultAddress(@RequestParam Long userId, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        return ResponseEntity.ok(userAddressService.getDefaultAddress(userId));
    }

    @PostMapping
    @Operation(summary = "주소 등록", description = "로그인된 회원의 새로운 배송지를 등록합니다.")
    public ResponseEntity<Void> addAddress(@RequestParam Long userId,
                                           @Valid @RequestBody UserAddressRequest request, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        userAddressService.addAddress(userId, request);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{addressId}")
    @Operation(summary = "주소 삭제", description = "특정 배송지를 삭제합니다.")
    public ResponseEntity<Void> deleteAddress(@RequestParam Long userId,
                                              @PathVariable Long addressId, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        userAddressService.deleteAddress(userId, addressId);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{addressId}/default")
    @Operation(summary = "기본 배송지 설정", description = "특정 주소를 기본 배송지로 설정합니다.")
    public ResponseEntity<Void> setDefaultAddress(@RequestParam Long userId,
                                                  @PathVariable Long addressId, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        userAddressService.setDefault(userId, addressId);
        return ResponseEntity.ok().build();
    }
}
