package com.mypetlog.mypetlogapi.service.boardService;

import com.mypetlog.mypetlogapi.board.dto.BoardCommentDTO;
import com.mypetlog.mypetlogapi.board.service.BoardCommentService;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
@Log4j2
class BoardCommentServiceTest {
    @Autowired
    private BoardCommentService boardCommentService;

    @Test
    void createComment() {
        BoardCommentDTO dto = BoardCommentDTO.builder()
                .boardId(1L)
                .authorId(1L)
                .content("테스트 댓글 내용")
                .build();

        BoardCommentDTO saved = boardCommentService.createComment(dto);
        log.info("Saved Comment: {}", saved);
    }

//    @Test
//    void findBoardCommentById() {
//        Long boardId = 1L;
//        List<BoardCommentDTO> comments = boardCommentService.findBoardCommentById(boardId);
//        log.info("Comments for board {}: {}", boardId, comments);
//
//        // 페이징 처리
//        Pageable pageable = PaginationUtils.createPageable(1, 10, "createdAt", false); // 정렬 기준은 필요에 따라
//
//        int start = (int) pageable.getOffset();
//        int end = Math.min((start + pageable.getPageSize()), comments.size());
//
//        Page<BoardCommentDTO> page = new PageImpl<>(comments.subList(start, end), pageable, comments.size());
//
//        PageResponse<BoardCommentDTO> response = PaginationUtils.toPageResponse(page, "댓글 페이징 테스트");
//
//        // then
//        log.info("PageResponse: {}", response);
//        assertEquals(comments.size(), response.getTotalElements());
//        assertEquals("댓글 페이징 테스트", response.getMessage());
//        assertFalse(response.getContent().isEmpty());
//
//    }

    @Test
    void updateComment() {
        BoardCommentDTO dto = BoardCommentDTO.builder()
                .id(2L)
                .content("업데이트된 댓글 내용")
                .build();

        BoardCommentDTO updated = boardCommentService.updateComment(dto.getId(), dto);
        log.info("Updated Comment: {}", updated);
    }

    @Test
    void deleteComment() {
        Long commentId = 2L;
        boardCommentService.deleteComment(commentId);
    }
}