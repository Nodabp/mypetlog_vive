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
@Tag(name = "Social Link API", description = "회원 소셜 계정 연동 API")
public class SocialLinkController {

    private final SocialLinkService socialLinkService;

    @PreAuthorize("permitAll()")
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

    @PreAuthorize("permitAll()")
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

