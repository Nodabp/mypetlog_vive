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
    private final com.mypetlog.mypetlogapi.board.security.CommunityOwnership ownership;

    @GetMapping("/{boardId}/files")
    public List<FileUpload> getBoardFiles(@PathVariable Long boardId) {
        return boardFileService.getFilesByBoardId(boardId);
    }

    @DeleteMapping("/{boardId}/files")
    public void deleteBoardFiles(@PathVariable Long boardId, org.springframework.security.core.Authentication auth) {
        ownership.board(auth, boardId);
        boardFileService.deleteFilesByBoardId(boardId);
    }

    @PutMapping(value="/{boardId}/files", consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public List<com.mypetlog.common.core.other.UploadResult> replaceBoardFiles(@PathVariable Long boardId,
            @RequestParam List<org.springframework.web.multipart.MultipartFile> files,
            org.springframework.security.core.Authentication auth) {
        ownership.board(auth, boardId);
        return boardFileService.replaceFiles(boardId, files);
    }
}
