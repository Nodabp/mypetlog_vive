package com.mypetlog.mypetlogapi.board.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.board.dto.BoardCommentDTO;
import com.mypetlog.mypetlogapi.board.service.BoardCommentService;
import com.mypetlog.mypetlogapi.login.UserQueryService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Log4j2
@RestController
@RequestMapping("/api/boards/comments")
@RequiredArgsConstructor
@Tag(name = "BoardComment API", description = "게시판 댓글 관련 API")
public class BoardCommentController {

    private final BoardCommentService boardCommentService;
    private final UserQueryService userQueryService;

    @PreAuthorize("permitAll()")
    @Operation(summary = "게시글 댓글 조회 (페이징)", description = "특정 게시글의 댓글 목록을 페이징 처리하여 조회합니다.")
    @GetMapping("/board/{boardId}")
    public ResponseEntity<ApiResponse<PageResponse<BoardCommentDTO>>> getCommentsByBoard(
            @PathVariable Long boardId,
            SearchRequest request) {

        PageResponse<BoardCommentDTO> response = boardCommentService.findCommentsByBoardId(boardId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }


    @Operation(summary = "댓글 작성", description = "새로운 댓글을 작성합니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<BoardCommentDTO>> createComment(@RequestBody BoardCommentDTO boardCommentDTO) {
        BoardCommentDTO createComment = boardCommentService.createComment(boardCommentDTO);
        return ResponseEntity.ok(ApiResponse.success(createComment));
    }

    @Operation(summary = "댓글 수정", description = "기존 댓글을 수정합니다.")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BoardCommentDTO>> updateComment(@PathVariable Long id, @RequestBody BoardCommentDTO boardCommentDTO) {
        BoardCommentDTO updateComment = boardCommentService.updateComment(id, boardCommentDTO);
        return ResponseEntity.ok(ApiResponse.success(updateComment));
    }

    @Operation(summary = "댓글 삭제", description = "댓글을 삭제합니다.")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteComment(@PathVariable Long id) {
        boardCommentService.deleteComment(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @Operation(summary = "내 댓글 조회 (페이징)", description = "로그인한 사용자가 작성한 댓글을 페이징 처리하여 조회합니다.")
    @GetMapping("/my")
    public ResponseEntity<ApiResponse<PageResponse<BoardCommentDTO>>> getMyComments(
            SearchRequest request,
            @RequestParam(required = false) String keyword
    ) {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        log.info("getMyBoards..... principal : {}" ,principal);

        // 콘텍스트에서 유저 추출
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String email = user.getUsername();

        // 쿼리서비스에서 유저 검색
        Users users = userQueryService.getCurrentUserByEmail(email);
        PageResponse<BoardCommentDTO> response = boardCommentService.searchMyComments(users.getId(), request, keyword);

        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
