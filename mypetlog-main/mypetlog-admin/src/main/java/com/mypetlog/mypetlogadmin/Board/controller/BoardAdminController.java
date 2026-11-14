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
import com.mypetlog.mypetlogadmin.Board.dto.BoardForm;
import com.mypetlog.mypetlogadmin.Board.service.BoardReferenceException;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.dao.DataIntegrityViolationException;
import java.security.Principal;

@Controller
@RequestMapping("/admin/board")
@RequiredArgsConstructor
public class BoardAdminController {

    private final BoardService boardService;

    @InitBinder("boardForm")
    void boardFields(WebDataBinder binder) {
        binder.setAllowedFields("title", "content", "categoryId", "petTypesId");
    }

    private String form(Model model, Long id) {
        model.addAttribute("boardId", id);
        model.addAttribute("categories", boardService.categories());
        model.addAttribute("petTypes", boardService.petTypes());
        return "board/board-form";
    }

    // 게시판 전체 조회 (페이징)
    @GetMapping("/list")
    public String listBoards(@ModelAttribute("search") SearchRequest request, Model model) {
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
        model.addAttribute("boardForm", new BoardForm());
        return form(model, null);
    }

    @PostMapping("/create")
    public String createBoard(@Valid @ModelAttribute("boardForm") BoardForm boardForm,
                              BindingResult errors, Principal principal, Model model,
                              HttpServletResponse response, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                var created = boardService.createBoard(boardForm, principal.getName());
                flash.addFlashAttribute("successMessage", "게시글을 작성했습니다.");
                return "redirect:/admin/board/" + created.getId();
            } catch (BoardReferenceException ex) { errors.rejectValue(ex.field(), "reference", ex.getMessage()); }
        }
        response.setStatus(400);
        return form(model, null);
    }

    @GetMapping("/{id:[0-9]+}/edit")
    public String editBoardForm(@PathVariable Long id, Model model) {
        BoardDTO boardDTO = boardService.findBoardById(id);
        model.addAttribute("boardForm", BoardForm.from(boardDTO));
        return form(model, id);
    }

    @PostMapping("/{id:[0-9]+}/edit")
    public String editBoard(@PathVariable Long id, @Valid @ModelAttribute("boardForm") BoardForm boardForm,
                            BindingResult errors, Model model, HttpServletResponse response, RedirectAttributes flash) {
        boardService.findBoardById(id);
        if (!errors.hasErrors()) {
            try {
                boardService.updateBoard(id, boardForm);
                flash.addFlashAttribute("successMessage", "게시글을 수정했습니다.");
                return "redirect:/admin/board/" + id;
            } catch (BoardReferenceException ex) { errors.rejectValue(ex.field(), "reference", ex.getMessage()); }
        }
        response.setStatus(400);
        return form(model, id);
    }

    @PostMapping("/{id:[0-9]+}/delete")
    public String deleteBoard(@PathVariable Long id, RedirectAttributes flash) {
        try {
            boardService.deleteBoard(id);
        } catch (DataIntegrityViolationException ex) {
            flash.addFlashAttribute("errorMessage", "연결된 데이터가 있어 삭제할 수 없습니다.");
            return "redirect:/admin/board/" + id;
        } catch (com.mypetlog.common.core.error.CustomException ex) {
            flash.addFlashAttribute("errorMessage", "사진을 정리하지 못해 게시글을 삭제하지 않았습니다. 다시 시도해 주세요.");
            return "redirect:/admin/board/" + id;
        }
        flash.addFlashAttribute("successMessage", "게시글을 삭제했습니다.");
        return "redirect:/admin/board/list";
    }

    @GetMapping("/popular")
    public String popularBoards(Model model) {
        List<BoardDTO> popularBoards = boardService.getPopularBoards(7, 5);
        model.addAttribute("popularBoards", popularBoards);
        return "board/board-popular";
    }
}
