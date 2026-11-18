package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class UserProfileFileService {

    private final UsersRepository usersRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader uploader;

    @Transactional
    public String uploadProfileImage(Long userId, MultipartFile file) {
        Users user = usersRepository.findProfileForUpdate(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        var previous = java.util.List.copyOf(fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("USER_PROFILE", userId));
        String publicUrl = uploader.upload(file, "USER_PROFILE", userId).getPublicUrl();
        for (var image : previous) uploader.deleteFile(image.getStoragePath());
        user.setProfileImageUrl(publicUrl);
        return publicUrl;
    }

    @Transactional
    public void deleteProfileImage(Long userId) {
        Users user = usersRepository.findProfileForUpdate(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        for (var image : fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("USER_PROFILE", userId)) {
            uploader.deleteFile(image.getStoragePath());
        }
        user.setProfileImageUrl(null);
    }
}
