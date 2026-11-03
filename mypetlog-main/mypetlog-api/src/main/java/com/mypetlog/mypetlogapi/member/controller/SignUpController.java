package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.member.dto.SignUpRequest;
import com.mypetlog.mypetlogapi.member.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/signup")
@RequiredArgsConstructor
public class SignUpController {

    private final UserService userService;

    @PreAuthorize("permitAll()")
    @Operation(summary = "회원 가입", description = "회원가입 합니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<String>> signup(@Valid @RequestBody SignUpRequest request) {
        userService.signUp(request);
        return ResponseEntity.ok(ApiResponse.success(null,"회원 가입에 성공 하였습니다."));
    }
}
