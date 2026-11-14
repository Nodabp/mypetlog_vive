package com.mypetlog.mypetlogapi.board.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.board.dto.BoardLikeDTO;
import com.mypetlog.mypetlogapi.board.service.BoardLikeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/boards/{boardId}/likes")
@RequiredArgsConstructor
@Tag(name = "Board Like API", description = "게시글 좋아요 관련 API")
public class BoardLikeController {

    private final BoardLikeService boardLikeService;
    private final com.mypetlog.mypetlogapi.board.security.CommunityOwnership ownership;

    @Operation(summary = "게시글 좋아요 등록", description = "특정 게시글에 좋아요를 추가합니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<BoardLikeDTO>> like(@PathVariable Long boardId,
                                                          @RequestParam Long userId, org.springframework.security.core.Authentication auth
    ) {
        userId=ownership.author(auth, userId);
        BoardLikeDTO dto = BoardLikeDTO.builder()
                .boardId(boardId)
                .userId(userId)
                .build();
        BoardLikeDTO liked = boardLikeService.like(dto);
        return ResponseEntity.ok(ApiResponse.success(liked));
    }

    @Operation(summary = "게시글 좋아요 취소", description = "특정 게시글에 대한 좋아요를 취소합니다.")
    @DeleteMapping("/{userId}")
    public ResponseEntity<ApiResponse<Void>> unlike(
            @PathVariable Long boardId,
            @PathVariable Long userId, org.springframework.security.core.Authentication auth
    ) {
        ownership.author(auth, userId);
        boardLikeService.unlike(boardId, userId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PreAuthorize("permitAll()")
    @Operation(summary = "특정 사용자의 게시글 좋아요 여부 조회", description = "해당 사용자가 특정 게시글에 좋아요를 눌렀는지 확인합니다.")
    @GetMapping("/check")
    public ResponseEntity<ApiResponse<Boolean>> hasLiked(
            @PathVariable Long boardId,
            @RequestParam Long userId, org.springframework.security.core.Authentication auth
    ) {
        ownership.author(auth, userId);
        boolean liked = boardLikeService.hasUserLiked(boardId, userId);
        return ResponseEntity.ok(ApiResponse.success(liked));
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "게시글 좋아요 수 조회", description = "특정 게시글의 좋아요 개수를 조회합니다.")
    @GetMapping("/count")
    public ResponseEntity<ApiResponse<Long>> countLikes(@PathVariable Long boardId) {
        Long count = boardLikeService.countLikes(boardId);
        return ResponseEntity.ok(ApiResponse.success(count));
    }
}
