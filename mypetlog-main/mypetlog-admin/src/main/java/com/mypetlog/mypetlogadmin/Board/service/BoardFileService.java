package com.mypetlog.mypetlogadmin.Board.service;

import com.mypetlog.common.core.other.FileUploader;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BoardFileService {
    private final FileUploadRepository fileUploadRepository;
    private final FileUploader fileUploader;

    public List<FileUpload> getFilesByBoardId(Long boardId) {
        return fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("BOARD", boardId);
    }

    @Transactional
    public void deleteFilesByBoardId(Long boardId) {
        for (FileUpload file : getFilesByBoardId(boardId)) {
            fileUploader.deleteFile(file.getStoragePath());
        }
    }
}