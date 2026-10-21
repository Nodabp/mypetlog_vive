package com.mypetlog.mypetlogapi.board.controller;

import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogapi.board.service.BoardFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/boards")
public class BoardFileController {

    private final BoardFileService boardFileService;

    @GetMapping("/{boardId}/files")
    public List<FileUpload> getBoardFiles(@PathVariable Long boardId) {
        return boardFileService.getFilesByBoardId(boardId);
    }

    @DeleteMapping("/{boardId}/files")
    public void deleteBoardFiles(@PathVariable Long boardId) {
        boardFileService.deleteFilesByBoardId(boardId);
    }
}
