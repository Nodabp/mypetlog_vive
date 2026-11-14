package com.mypetlog.mypetlogapi.market.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.entity.market.MarketTransaction;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketTransactionDTO;
import com.mypetlog.mypetlogapi.market.service.MarketTransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.market.security.MarketAccess;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/market/transactions")
@RequiredArgsConstructor
@Tag(name = "Market Transaction API", description = "상품 거래 관련 API")
public class MarketTransactionController {
    private final MarketAccess access;

    private final MarketTransactionService transactionService;

    @Operation(summary = "거래 요청", description = "상품 거래 요청을 생성합니다.")
    @PostMapping("/{productId}")
    public ResponseEntity<ApiResponse<MarketTransactionDTO>> requestTransaction(
            @PathVariable Long productId,
            @RequestBody(required = false) String note,
            Authentication authentication
    ) {
        Users user=access.user(authentication);
        MarketTransactionDTO dto = transactionService.requestTransaction(productId, user, note);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "거래 상태 변경", description = "본인의 거래 상태만 변경할 수 있습니다.")
    @PatchMapping("/{transactionId}/status")
    public ResponseEntity<ApiResponse<MarketTransactionDTO>> updateStatus(
            @PathVariable Long transactionId,
            @RequestParam MarketTransaction.Status status,
            Authentication authentication
    ) {
        Users user=access.user(authentication);
        MarketTransactionDTO dto = transactionService.updateTransactionStatus(transactionId, status, user);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "단건 거래 조회", description = "거래 단건 조회")
    @GetMapping("/{transactionId}")
    public ResponseEntity<ApiResponse<MarketTransactionDTO>> getTransaction(
            @PathVariable Long transactionId, Authentication authentication
    ) {
        access.requireTransactionParty(authentication, transactionId);
        MarketTransactionDTO dto = transactionService.getTransaction(transactionId);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @Operation(summary = "나의 거래 목록 조회", description = "구매자 기준 거래 목록 조회 (페이징)")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<PageResponse<MarketTransactionDTO>>> getMyTransactions(
            Authentication authentication,
            SearchRequest request
    ) {
        Users user=access.user(authentication);
        PageResponse<MarketTransactionDTO> pageResponse = transactionService.getMyTransactions(user.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(pageResponse));
    }
    @GetMapping("/selling")
    public ResponseEntity<ApiResponse<PageResponse<MarketTransactionDTO>>> getSellingTransactions(Authentication authentication, SearchRequest request) {
        return ResponseEntity.ok(ApiResponse.success(transactionService.getSellingTransactions(access.user(authentication).getId(),request)));
    }

}
