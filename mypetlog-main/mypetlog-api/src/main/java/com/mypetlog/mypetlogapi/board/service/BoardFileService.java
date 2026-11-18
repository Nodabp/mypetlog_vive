package com.mypetlog.mypetlogapi.board.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import com.mypetlog.mypetlogapi.repository.boardRepository.BoardAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@Service @RequiredArgsConstructor
public class BoardFileService {
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader uploader;
    private final BoardAPIRepository boards;

    public List<FileUpload> getFilesByBoardId(Long boardId) {
        return fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("BOARD", boardId);
    }

    private void lockBoard(Long boardId) {
        if(boardId==null || boardId<1) throw new CustomException(ErrorCode.INVALID_INPUT);
        boards.findForUpdate(boardId).orElseThrow(()->new CustomException(ErrorCode.BOARD_NOT_FOUND));
    }

    @Transactional
    public List<UploadResult> replaceFiles(Long boardId, List<MultipartFile> incoming) {
        if(incoming==null || incoming.isEmpty() || incoming.size()>5) throw new CustomException(ErrorCode.INVALID_INPUT);
        lockBoard(boardId);
        var previous=List.copyOf(getFilesByBoardId(boardId));
        // Finish all new transfers before touching old photos. On failure the
        // uploader compensates its new paths and rolls back their metadata.
        var uploaded=uploader.uploadFiles(incoming,"BOARD",boardId);
        for(var file:previous) uploader.deleteFile(file.getStoragePath());
        return uploaded;
    }

    @Transactional
    public void deleteFilesByBoardId(Long boardId) {
        lockBoard(boardId);
        for(var file:getFilesByBoardId(boardId)) uploader.deleteFile(file.getStoragePath());
    }
}
