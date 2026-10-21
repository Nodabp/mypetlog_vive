package com.mypetlog.mypetlogapi.board.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.board.dto.BoardDTO;
import com.mypetlog.mypetlogapi.board.dto.BoardSearchRequest;
import com.mypetlog.mypetlogapi.board.service.BoardFileService;
import com.mypetlog.mypetlogapi.board.service.BoardService;
import com.mypetlog.mypetlogapi.login.UserQueryService;
import com.mypetlog.mypetlogapi.login.security.CustomUserDetailsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Log4j2
@RestController
@RequestMapping("/api/boards")
@RequiredArgsConstructor
@Tag(name = "Board API", description = "게시판 관련 API")
public class BoardController {

    private final BoardService boardService;
    private final BoardFileService boardFileService;
    private final UserQueryService userQueryService;


    @PreAuthorize("permitAll()")
    @Operation(summary = "전체 게시글 조회 (페이징)", description = "게시글 목록을 페이징 처리하여 조회합니다.")
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BoardDTO>>> getBoards(SearchRequest request) {
        PageResponse<BoardDTO> response = boardService.findBoardAll(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PreAuthorize("permitAll()")
    @Operation(summary = "인기글 조회", description = "최근 N일 기준 인기글 목록을 조회합니다.")
    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<List<BoardDTO>>> getPopularBoards(
            @RequestParam(defaultValue = "7") int days,
            @RequestParam(defaultValue = "5") int limit
    ) {
        List<BoardDTO> popularBoards = boardService.getPopularBoards(days, limit);
        return ResponseEntity.ok(ApiResponse.success(popularBoards));
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "게시글 단건 조회", description = "게시글 ID로 단건 조회합니다.")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BoardDTO>> getBoard(@PathVariable Long id) {
        BoardDTO board = boardService.findBoardById(id);
        return ResponseEntity.ok(ApiResponse.success(board));
    }

    @Operation(summary = "게시글 생성", description = "새로운 게시글을 생성합니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<BoardDTO>> createBoard(@RequestBody BoardDTO dto) {
        BoardDTO created = boardService.createBoard(dto);
        return ResponseEntity.ok(ApiResponse.success(created));
    }
    @Operation(summary = "게시글 수정", description = "기존 게시글을 수정합니다.")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BoardDTO>> updateBoard(@PathVariable Long id, @RequestBody BoardDTO dto) {
        BoardDTO updated = boardService.updateBoard(id, dto);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @Operation(summary = "게시글 삭제", description = "사용자가 작성한 게시글을 삭제합니다.")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteBoard(@PathVariable Long id) {

        // 게시글 삭제
        boardService.deleteBoard(id);

        // 파일삭제
        boardFileService.deleteFilesByBoardId(id);

        return ResponseEntity.ok(ApiResponse.success(null,"게시글 삭제 성공"));
    }
    @PreAuthorize("permitAll()")
    @Operation(summary = "게시글 조회 (petTypeId 또는 categoryId 기준, 페이징 , 검색포함.)",
            description = "petTypeId 또는 categoryId로 게시글 목록을 페이징 처리하여 조회합니다.")
    @GetMapping("/list")
    public ResponseEntity<ApiResponse<PageResponse<BoardDTO>>> getBoardsByPetTypeOrCategorySearch(
            @RequestParam(required = false) Long petTypeId,
            @RequestParam(required = false) Long categoryId,
            BoardSearchRequest request) {

        PageResponse<BoardDTO> response = boardService.searchBoards(petTypeId, categoryId, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "내 게시글 조회 (페이징 + 검색)")
    @GetMapping("/my")
    public ResponseEntity<?> getMyBoards(BoardSearchRequest request) {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        log.info("getMyBoards..... principal : {}" ,principal);

        // 콘텍스트에서 유저 추출
        User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String email = user.getUsername();

        // 쿼리서비스에서 유저 검색
        Users users = userQueryService.getCurrentUserByEmail(email);

        // 유저아이디 내려주기
        PageResponse<BoardDTO> page = boardService.searchMyBoards(users.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(page));
    }
}
