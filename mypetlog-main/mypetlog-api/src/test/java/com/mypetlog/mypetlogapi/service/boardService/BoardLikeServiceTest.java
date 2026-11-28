package com.mypetlog.mypetlogapi.service.boardService;

import com.mypetlog.mypetlogapi.board.dto.BoardLikeDTO;
import com.mypetlog.mypetlogapi.board.service.BoardLikeService;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@Log4j2
// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class BoardLikeServiceTest {
    @Autowired
    private BoardLikeService boardLikeService;

    @Test
    void like() {
        BoardLikeDTO dto = BoardLikeDTO.builder()
                .boardId(1L)
                .userId(1L)
                .build();

        BoardLikeDTO saved = boardLikeService.like(dto);
        log.info("saved:{}", saved);
        long count = boardLikeService.countLikes(dto.getBoardId());
        log.info("좋아요 성공 후 개수: {}", count);
    }

    @Test
    void unlike() {
        Long boardId = 1L;
        Long userId = 1L;

        boardLikeService.unlike(boardId, userId);
        long count = boardLikeService.countLikes(boardId);
        log.info("좋아요 취소 후 개수: {}", count);
    }

    @Test
    void countLikes() {
        Long boardId = 1L;

        long count = boardLikeService.countLikes(boardId);
        log.info("현재 좋아요 개수: {}", count);
    }
}