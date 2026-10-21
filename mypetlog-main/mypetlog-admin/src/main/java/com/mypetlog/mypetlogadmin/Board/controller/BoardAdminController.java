package com.mypetlog.mypetlogadmin.Board.controller;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.mypetlogadmin.Board.dto.BoardDTO;
import com.mypetlog.mypetlogadmin.Board.service.BoardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/admin/board")
@RequiredArgsConstructor
public class BoardAdminController {

    private final BoardService boardService;

    // 게시판 전체 조회 (페이징)
    @GetMapping("/list")
    public String listBoards(@ModelAttribute SearchRequest request, Model model) {
        PageResponse<BoardDTO> pageResponse = boardService.findBoardAll(request);
        model.addAttribute("page", pageResponse);
        return "board/board-list";
    }

    @GetMapping("/{id:[0-9]+}")
    public String viewBoard(@PathVariable Long id, Model model) {
        BoardDTO boardDTO = boardService.findBoardById(id);
        model.addAttribute("board", boardDTO);
        return "board/board-view";
    }

    @GetMapping("/create")
    public String createBoardForm(Model model) {
        model.addAttribute("board", new BoardDTO());
        return "board/board-form";
    }

    @PostMapping("/create")
    public String createBoard(@ModelAttribute BoardDTO boardDTO) {
        boardService.createBoard(boardDTO);
        return "redirect:/admin/board/list"; // 수정
    }

    @GetMapping("/{id:[0-9]+}/edit")
    public String editBoardForm(@PathVariable Long id, Model model) {
        BoardDTO boardDTO = boardService.findBoardById(id);
        model.addAttribute("board", boardDTO);
        return "board/board-form";
    }

    @PostMapping("/{id:[0-9]+}/edit")
    public String editBoard(@PathVariable Long id, @ModelAttribute BoardDTO boardDTO) {
        boardService.updateBoard(id, boardDTO);
        return "redirect:/admin/board/" + id;
    }

    @PostMapping("/{id:[0-9]+}/delete")
    public String deleteBoard(@PathVariable Long id,
                              @RequestParam Long currentUserId) {
        boardService.deleteBoard(id, currentUserId);
        return "redirect:/admin/board/list"; // 수정
    }

    @GetMapping("/popular")
    public String popularBoards(Model model) {
        List<BoardDTO> popularBoards = boardService.getPopularBoards(7, 5);
        model.addAttribute("popularBoards", popularBoards);
        return "board/board-popular";
    }
}