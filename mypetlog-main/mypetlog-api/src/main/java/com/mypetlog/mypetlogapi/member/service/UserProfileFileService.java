package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
@RequiredArgsConstructor
@Log4j2
public class UserProfileFileService {

    private final UsersRepository usersRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpConfig ftpConfig;

    @Transactional
    public String uploadProfileImage(Long userId, MultipartFile file) {
        Users user = usersRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        try {
            String relativePath = "user/profile/" + userId + "/" + file.getOriginalFilename();

            FtpUtils.uploadFile(ftpConfig, relativePath, file.getInputStream());

            String publicUrl = ftpConfig.buildPublicUrl(relativePath);

            FileUpload fileUpload = FileUpload.builder()
                    .storageProvider("FTP")
                    .storagePath(relativePath)
                    .publicUrl(publicUrl)
                    .originalFilename(file.getOriginalFilename())
                    .contentType(file.getContentType())
                    .sizeBytes(file.getSize())
                    .targetType("USER_PROFILE")
                    .targetId(userId)
                    .build();
            fileUploadRepository.save(fileUpload);

            user.setProfileImageUrl(publicUrl);

            return publicUrl;
        } catch (IOException e) {
            log.error("프로필 이미지 업로드 실패: {}", file.getOriginalFilename(), e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Transactional
    public void deleteProfileImage(Long userId) {
        Users user = usersRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        String imagePath = user.getProfileImageUrl();
        if (imagePath == null) return;

        try {
            boolean deleted = FtpUtils.deleteFile(ftpConfig, imagePath);
            if (deleted) log.info("프로필 이미지 삭제 성공: {}", imagePath);
            else log.warn("프로필 이미지 삭제 실패: {}", imagePath);

            fileUploadRepository.findByTargetTypeAndTargetId("USER_PROFILE", userId)
                    .forEach(fileUploadRepository::delete);

            user.setProfileImageUrl(null);

        } catch (Exception e) {
            log.error("프로필 이미지 삭제 중 오류 발생: {}", imagePath, e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
