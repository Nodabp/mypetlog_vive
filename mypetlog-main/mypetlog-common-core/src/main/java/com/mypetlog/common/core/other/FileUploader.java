package com.mypetlog.common.core.other;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FileUploader {

    /*
     param file       업로드할 파일
     param targetType 연관 대상 타입 (enum.name() 등)
     param targetId   연관 대상 PK
     return 업로드 결과 정보
     */

    UploadResult upload(MultipartFile file, String targetType, Long targetId);

    List<UploadResult> uploadFiles(List<MultipartFile> files, String targetType, Long targetId);
    // 멀티파일 업로드

    Boolean deleteFile(String storagePath);
}
