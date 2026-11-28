package com.mypetlog.mypetlogapi.service.boardService;

import com.mypetlog.mypetlogapi.board.dto.BoardDTO;
import com.mypetlog.mypetlogapi.board.service.BoardService;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@Log4j2
// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class BoardServiceTest {
    @Autowired
    private BoardService boardService;


    @Test
    void createBoard() {
        BoardDTO dto = BoardDTO.builder()
                .title("테스트 게시글")
                .content("테스트 내용")
                .authorId(1L)
                .categoryId(1L)
                .build();
        BoardDTO saved = boardService.createBoard(dto);
        log.info(saved);
    }

    @Test
    void findBoardById() {
        BoardDTO board = boardService.findBoardById(3L);
        log.info(board);
    }

    @Test
    void findBoardAll() {
        List<BoardDTO> boards = boardService.findBoardAll();
        log.info(boards);
    }

    @Test
    void updateBoard() {
        BoardDTO board = boardService.findBoardById(3L);
        board.setTitle("수정된 제목");
        BoardDTO updated = boardService.updateBoard(board.getId(), board);
        log.info(updated);
    }

//    @Test
//    void deleteBoard() {
//        boardService.deleteBoard(3L);
//    }

    @Test
    void getPopularBoards() {
        List<BoardDTO> popularBoards = boardService.getPopularBoards(7, 10);
        popularBoards.forEach(b -> System.out.println(b.getTitle()));
    }
}