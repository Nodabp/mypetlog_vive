package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.member.service.UserProfileFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/members/profile/files")
@RequiredArgsConstructor
@Tag(name = "Member Profile File API", description = "회원 프로필 이미지 업로드/삭제 API")
public class UserProfileFileController {

    private final UserProfileFileService profileFileService;
    private final MemberOwnership ownership;

    @Operation(summary = "프로필 이미지 업로드", description = "회원 프로필 이미지를 업로드합니다.")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<String>> uploadProfileImage(
            @RequestParam Long userId,
            @RequestPart("file") MultipartFile file, Authentication authentication) {
        ownership.requireOwner(authentication, userId);

        String uploadedPath = profileFileService.uploadProfileImage(userId, file);
        return ResponseEntity.ok(ApiResponse.success(uploadedPath));
    }

    @Operation(summary = "프로필 이미지 삭제", description = "회원 프로필 이미지를 삭제합니다.")
    @DeleteMapping("/delete")
    public ResponseEntity<ApiResponse<Void>> deleteProfileImage(@RequestParam Long userId, Authentication authentication) {
        ownership.requireOwner(authentication, userId);
        profileFileService.deleteProfileImage(userId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
