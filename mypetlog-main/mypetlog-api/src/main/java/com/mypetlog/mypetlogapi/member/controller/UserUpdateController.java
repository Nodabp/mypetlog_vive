package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.mypetlogapi.member.dto.UserUpdateRequest;
import com.mypetlog.mypetlogapi.member.service.UserUpdateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User API", description = "사용자 회원정보 관련 API")
public class UserUpdateController {
    private final UserUpdateService userUpdateService;
    private final MemberOwnership ownership;

    @PutMapping
    @Operation(summary = "회원정보 수정", description = "사용자의 기본 정보, 비밀번호, 주소를 한 번에 수정합니다.")
    public ResponseEntity<Void> updateUser(@Valid @RequestBody UserUpdateRequest dto, Authentication authentication) {
        ownership.requireOwner(authentication, dto.getUserId());
        userUpdateService.updateUser(dto);
        return ResponseEntity.ok().build();
    }
}
