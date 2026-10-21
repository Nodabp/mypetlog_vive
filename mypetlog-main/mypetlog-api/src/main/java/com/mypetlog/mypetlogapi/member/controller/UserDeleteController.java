package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.mypetlogapi.member.dto.UserDeleteRequest;
import com.mypetlog.mypetlogapi.member.service.UserDeleteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User API", description = "사용자 회원정보 관련 API")
public class UserDeleteController {

    private final UserDeleteService deleteService;

    @DeleteMapping
    @Operation(summary = "회원 탈퇴", description = "사용자의 계정을 탈퇴 처리합니다.")
    public ResponseEntity<Void> deleteUser(@RequestBody UserDeleteRequest dto) {
        deleteService.deleteUser(dto.getUserId(), dto.getCurrentPassword());
        return ResponseEntity.ok().build();
    }
}
