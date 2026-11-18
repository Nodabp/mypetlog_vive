package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.member.service.SocialLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/social")
@RequiredArgsConstructor
@Tag(name = "Social Link API", description = "직접 소셜 계정 연동은 비활성화되어 있습니다. OAuth2 인증 경로를 이용하세요.")
public class SocialLinkController {

    private final SocialLinkService socialLinkService;

    @PreAuthorize("denyAll()")
    @Operation(summary = "카카오 계정 연동")
    @PostMapping("/kakao")
    public ResponseEntity<ApiResponse<Void>> linkKakao(
            @RequestParam Long userId,
            @RequestParam String providerUserId,
            @RequestParam String email,
            @RequestParam String avatarUrl) {

        socialLinkService.linkProvider(userId, "kakao", providerUserId, email, avatarUrl);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PreAuthorize("denyAll()")
    @Operation(summary = "구글 계정 연동")
    @PostMapping("/google")
    public ResponseEntity<ApiResponse<Void>> linkGoogle(
            @RequestParam Long userId,
            @RequestParam String providerUserId,
            @RequestParam String email,
            @RequestParam String avatarUrl) {

        socialLinkService.linkProvider(userId, "google", providerUserId, email, avatarUrl);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}

