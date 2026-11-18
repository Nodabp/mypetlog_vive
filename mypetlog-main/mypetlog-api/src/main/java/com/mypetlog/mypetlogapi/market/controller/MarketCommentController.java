package com.mypetlog.mypetlogapi.market.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketCommentDTO;
import com.mypetlog.mypetlogapi.market.service.MarketCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.market.security.MarketAccess;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/market/comments")
@RequiredArgsConstructor
@Tag(name = "MarketComment API", description = "중고거래 상품 댓글 API")
public class MarketCommentController {
    private final MarketAccess access;

    private final MarketCommentService commentService;

    @Operation(summary = "댓글 등록", description = "특정 상품에 댓글을 작성합니다.")
    @PostMapping("/{productId}")
    public ResponseEntity<ApiResponse<MarketCommentDTO>> createComment(
            @PathVariable Long productId,
            Authentication authentication,
            @RequestBody String content
    ) {
        Users user=access.user(authentication);
        access.visible(authentication,productId);
        MarketCommentDTO created = commentService.createComment(productId, user, content);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @Operation(summary = "댓글 조회 (상품별, 페이징)", description = "상품별 댓글 목록을 조회합니다.")
    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<PageResponse<MarketCommentDTO>>> getCommentsByProduct(
            @PathVariable Long productId,
            SearchRequest request, Authentication authentication
    ) {
        access.visible(authentication,productId);
        PageResponse<MarketCommentDTO> response = commentService.getCommentsByProduct(productId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "댓글 수정", description = "본인이 작성한 댓글을 수정합니다.")
    @PutMapping("/{commentId}")
    public ResponseEntity<ApiResponse<MarketCommentDTO>> updateComment(
            @PathVariable Long commentId,
            Authentication authentication,
            @RequestBody String content
    ) {
        Users user=access.user(authentication);
        MarketCommentDTO updated = commentService.updateComment(commentId, user, content);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @Operation(summary = "댓글 삭제", description = "본인이 작성한 댓글을 삭제합니다.")
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            Authentication authentication
    ) {
        Users user=access.user(authentication);
        commentService.deleteComment(commentId, user);
        return ResponseEntity.noContent().build();
    }
}
