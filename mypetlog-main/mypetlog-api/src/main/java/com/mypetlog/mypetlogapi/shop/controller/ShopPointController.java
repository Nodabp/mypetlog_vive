package com.mypetlog.mypetlogapi.shop.controller;

import com.mypetlog.mypetlogapi.shop.dto.ShopPointDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopPointHistoryDTO;
import com.mypetlog.mypetlogapi.shop.service.ShopPointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/points")
@Tag(name = "ShopPoint API", description = "포인트 조회 관련 API")
@RequiredArgsConstructor
public class ShopPointController {

    private final ShopPointService pointService;
    private final com.mypetlog.mypetlogapi.shop.security.ShopOwnership ownership;

    @Operation(summary = "내 포인트 잔액 조회")
    @GetMapping("/balance")
    public ShopPointDTO getBalance(@RequestParam Long userId, org.springframework.security.core.Authentication authentication) {
        ownership.user(authentication,userId);
        return pointService.getPointBalance(userId);
    }

    @Operation(summary = "내 포인트 사용/적립 내역 조회")
    @GetMapping("/history")
    public List<ShopPointHistoryDTO> getHistory(@RequestParam Long userId, org.springframework.security.core.Authentication authentication) {
        ownership.user(authentication,userId);
        return pointService.getPointHistory(userId);
    }
}
