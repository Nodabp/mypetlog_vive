package com.mypetlog.mypetlogadmin.file;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FileUploader;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.ThumbnailConfig;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.common.core.util.FileUtils;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.common.core.util.StoragePathGenerator;
import com.mypetlog.common.core.util.ThumbnailUtils;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;

@Log4j2
@Service
@RequiredArgsConstructor
public class FtpFileUploader implements FileUploader {

    private final FtpConfig ftpConfig;
    private final ThumbnailConfig thumbnailConfig;
    private final FileUploadRepository fileUploadRepository;

    @Override
    @Transactional
    public UploadResult upload(MultipartFile file, String targetType, Long targetId) {

        String originalFilename = Objects.requireNonNull(file.getOriginalFilename(), "파일 이름이 없습니다.");

        // 검증
        if (!thumbnailConfig.isExtensionAllowed(originalFilename)) {
            throw new CustomException(ErrorCode.INVALID_FILE_TYPE);
        }
        if (file.getSize() > thumbnailConfig.getMaxSizeBytes()) {
            throw new CustomException(ErrorCode.FILE_TOO_LARGE);
        }

        // 저장 경로 생성
        String storagePath = StoragePathGenerator.generate(targetType, targetId, originalFilename);
        log.info("원본 저장 경로: {}", storagePath);

        try {
            // 원본 업로드
            try (InputStream in = file.getInputStream()) {
                FtpUtils.uploadFile(ftpConfig, storagePath, in);
            }

            // 이미지면 썸네일 업로드 (DB에는 저장하지 않음)
            if (file.getContentType() != null && file.getContentType().startsWith("image/")) {
                String thumbPath = StoragePathGenerator.withExtension(
                        StoragePathGenerator.generateThumbnailPath(storagePath),
                        "jpg"
                );
                log.info("썸네일 저장 경로: {}", thumbPath);

                try (InputStream in = file.getInputStream();
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {

                    ThumbnailUtils.writeThumbnail(
                            in,
                            out,
                            thumbnailConfig.getThumbnailWidth(),
                            thumbnailConfig.getThumbnailHeight(),
                            thumbnailConfig.getQuality(),
                            true,   // cropToFill
                            true,   // useExifOrientation
                            "jpg"   // 출력 포맷
                    );

                    FtpUtils.uploadFile(ftpConfig, thumbPath, new ByteArrayInputStream(out.toByteArray()));
                }
            }

            // 업로드 성공 → 메타데이터 DB 저장
            String publicUrl = ftpConfig.buildPublicUrl(storagePath);
            String checksum = FileUtils.calculateChecksum(file);
            LocalDateTime now = LocalDateTime.now();

            FileUpload entity = new FileUpload();
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            entity.setDeletedAt(null);
            entity.setChecksum(checksum);
            entity.setContentType(file.getContentType());
            entity.setOriginalFilename(originalFilename);
            entity.setPublicUrl(publicUrl);
            entity.setSizeBytes(file.getSize());
            entity.setStoragePath(storagePath);
            entity.setStorageProvider("FTP"); // 필요 시 ftpConfig에서 제공자명 가져오도록 변경 일단 ftp 업로드라 하드코딩.
            entity.setTargetId(targetId);
            entity.setTargetType(targetType);

            fileUploadRepository.save(entity);

            // 클라이언트 응답
            return UploadResult.builder()
                    .fileName(storagePath)
                    .originalFileName(originalFilename)
                    .publicUrl(publicUrl)
                    .sizeBytes(file.getSize())
                    .contentType(file.getContentType())
                    .checksum(checksum)
                    .build();

        } catch (Exception e) {
            log.error("FTP 업로드 중 오류 발생", e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Override
    @Transactional
    public List<UploadResult> uploadFiles(List<MultipartFile> files, String targetType, Long targetId) {
        if (files == null || files.isEmpty()) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        Map<MultipartFile, String> filePathMap = new LinkedHashMap<>();
        Map<String, InputStream> fileStreams = new LinkedHashMap<>();
        List<UploadResult> results = new ArrayList<>();

        try {
            for (MultipartFile file : files) {
                validateFile(file);
                String path = StoragePathGenerator.generate(targetType, targetId, file.getOriginalFilename());
                filePathMap.put(file, path);
                fileStreams.put(path, file.getInputStream());
            }

            FtpUtils.uploadFilesSequential(ftpConfig, fileStreams);

            for (MultipartFile file : files) {
                String path = filePathMap.get(file);
                if (isImage(file)) {
                    processThumbnail(file, path);
                }
                UploadResult result = saveMetadata(file, path, targetType, targetId);
                results.add(result);
            }

            return results;

        } catch (Exception e) {
            log.error("파일 업로드 중 오류 발생", e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        } finally {
            fileStreams.values().forEach(is -> {
                try {
                    is.close();
                } catch (Exception ignore) {
                }
            });
        }
    }


    @Override
    @Transactional
    public Boolean deleteFile(String storagePath) {
        try {
            boolean deletedOriginal = FtpUtils.deleteFile(ftpConfig, storagePath);

            // 썸네일 경로 생성 (jpg 고정)
            String thumbPath = StoragePathGenerator.withExtension(
                    StoragePathGenerator.generateThumbnailPath(storagePath),
                    "jpg"
            );

            boolean deletedThumb = FtpUtils.deleteFile(ftpConfig, thumbPath);

            // DB soft delete 처리
            fileUploadRepository.findByStoragePath(storagePath).ifPresent(entity -> {
                entity.setDeletedAt(LocalDateTime.now());
                fileUploadRepository.save(entity);
            });

            return deletedOriginal || deletedThumb; // 둘 중 하나라도 삭제 성공하면 true
        } catch (Exception e) {
            log.error("FTP 파일 삭제 중 오류 발생", e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }


    // 재사용을 위한 분리

    private void validateFile(MultipartFile file) {
        String name = Objects.requireNonNull(file.getOriginalFilename(), "파일 이름이 없습니다.");
        if (!thumbnailConfig.isExtensionAllowed(name)) {
            throw new CustomException(ErrorCode.INVALID_FILE_TYPE);
        }
        if (file.getSize() > thumbnailConfig.getMaxSizeBytes()) {
            throw new CustomException(ErrorCode.FILE_TOO_LARGE);
        }
    }

    private boolean isImage(MultipartFile file) {
        return file.getContentType() != null && file.getContentType().startsWith("image/");
    }

    private void processThumbnail(MultipartFile file, String originalPath) throws IOException {
        String thumbPath = StoragePathGenerator.withExtension(
                StoragePathGenerator.generateThumbnailPath(originalPath), "jpg");

        try (InputStream in = file.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ThumbnailUtils.writeThumbnail(
                    in, out,
                    thumbnailConfig.getThumbnailWidth(),
                    thumbnailConfig.getThumbnailHeight(),
                    thumbnailConfig.getQuality(),
                    true, true, "jpg"
            );
            FtpUtils.uploadFile(ftpConfig, thumbPath, new ByteArrayInputStream(out.toByteArray()));
        }
    }

    private UploadResult saveMetadata(MultipartFile file, String path, String targetType, Long targetId) {
        String publicUrl = ftpConfig.buildPublicUrl(path);
        String checksum = FileUtils.calculateChecksum(file);
        LocalDateTime now = LocalDateTime.now();

        FileUpload entity = new FileUpload();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setChecksum(checksum);
        entity.setContentType(file.getContentType());
        entity.setOriginalFilename(file.getOriginalFilename());
        entity.setPublicUrl(publicUrl);
        entity.setSizeBytes(file.getSize());
        entity.setStoragePath(path);
        entity.setStorageProvider("FTP");
        entity.setTargetId(targetId);
        entity.setTargetType(targetType);

        fileUploadRepository.save(entity);

        return UploadResult.builder()
                .fileName(path)
                .originalFileName(file.getOriginalFilename())
                .publicUrl(publicUrl)
                .sizeBytes(file.getSize())
                .contentType(file.getContentType())
                .checksum(checksum)
                .build();
    }


}