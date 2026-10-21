package com.mypetlog.mypetlogapi.board.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.common.core.util.StoragePathGenerator;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.mypetlog.entity.system.FileUpload;

import java.util.List;

@Service
@RequiredArgsConstructor
@Log4j2
public class BoardFileService {

    private final FileUploadRepository fileUploadRepository;
    private final FtpConfig ftpConfig;

    // 게시글 사진 조회
    public List<FileUpload> getFilesByBoardId(Long boardId) {
        return fileUploadRepository.findByTargetTypeAndTargetId("BOARD", boardId);
    }

    // 게시글 사진 삭제
    @Transactional
    public void deleteFilesByBoardId(Long boardId) {
        List<FileUpload> files = fileUploadRepository.findByTargetTypeAndTargetId("BOARD", boardId);
        // 널 포인트 체크.
        if (files == null) return;

        for (FileUpload file : files) {
            try {
                boolean deleted = FtpUtils.deleteFile(ftpConfig, file.getStoragePath());
                if (deleted) log.info("원본 파일 삭제 성공: {}", file.getStoragePath());
                else log.warn("원본 파일 삭제 실패: {}", file.getStoragePath());

                if (file.getContentType() != null && file.getContentType().startsWith("image/")) {
                    String thumbPath = StoragePathGenerator.withExtension(
                            StoragePathGenerator.generateThumbnailPath(file.getStoragePath()), "jpg");
                    boolean thumbDeleted = FtpUtils.deleteFile(ftpConfig, thumbPath);
                    if (thumbDeleted) log.info("썸네일 삭제 성공: {}", thumbPath);
                    else log.warn("썸네일 삭제 실패: {}", thumbPath);
                }

                fileUploadRepository.delete(file);

            } catch (Exception e) {
                log.error("파일 삭제 중 오류 발생: {}", file.getStoragePath(), e);
                throw new CustomException(ErrorCode.INTERNAL_ERROR);
            }
        }
    }
}

