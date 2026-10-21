package com.mypetlog.mypetlogapi.pet.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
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
public class PetProfileFileService {

    private final PetAPIRepository petAPIRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpConfig ftpConfig;

    @Transactional
    public String uploadPetImage(Long petId, MultipartFile file) {
        Pet pet = petAPIRepository.findById(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.DATA_NOT_FOUND));

        try {
            String relativePath = "pet/profile/" + petId + "/" + file.getOriginalFilename();

            FtpUtils.uploadFile(ftpConfig, relativePath, file.getInputStream());

            String publicUrl = ftpConfig.buildPublicUrl(relativePath);

            FileUpload fileUpload = FileUpload.builder()
                    .storageProvider("FTP")
                    .storagePath(relativePath)
                    .publicUrl(publicUrl)
                    .originalFilename(file.getOriginalFilename())
                    .contentType(file.getContentType())
                    .sizeBytes(file.getSize())
                    .targetType("PET")
                    .targetId(petId)
                    .build();
            fileUploadRepository.save(fileUpload);

            pet.setPhotoUrl(publicUrl);

            return publicUrl;
        } catch (IOException e) {
            log.error("펫 이미지 업로드 실패: {}", file.getOriginalFilename(), e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Transactional
    public void deletePetImage(Long petId) {
        Pet pet = petAPIRepository.findById(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.DATA_NOT_FOUND));

        String imagePath = pet.getPhotoUrl();
        if (imagePath == null) return;

        try {
            boolean deleted = FtpUtils.deleteFile(ftpConfig, imagePath);
            if (deleted) log.info("펫 이미지 삭제 성공: {}", imagePath);
            else log.warn("펫 이미지 삭제 실패: {}", imagePath);

            fileUploadRepository.findByTargetTypeAndTargetId("PET", petId)
                    .forEach(fileUploadRepository::delete);

            pet.setPhotoUrl(null);

        } catch (Exception e) {
            log.error("펫 이미지 삭제 중 오류 발생: {}", imagePath, e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
