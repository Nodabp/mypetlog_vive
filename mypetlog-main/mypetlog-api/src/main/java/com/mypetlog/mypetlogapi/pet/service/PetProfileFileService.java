package com.mypetlog.mypetlogapi.pet.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;

import com.mypetlog.entity.pet.Pet;

import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PetProfileFileService {

    private final PetAPIRepository petAPIRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader uploader;

    @Transactional
    public String uploadPetImage(Long petId, MultipartFile file) {
        Pet pet = petAPIRepository.findProfileForUpdate(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.DATA_NOT_FOUND));

        var previous = java.util.List.copyOf(fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET", petId));
        String publicUrl = uploader.upload(file, "PET", petId).getPublicUrl();
        for (var image : previous) uploader.deleteFile(image.getStoragePath());
        pet.setPhotoUrl(publicUrl);
        return publicUrl;
    }

    @Transactional
    public void deletePetImage(Long petId) {
        Pet pet = petAPIRepository.findProfileForUpdate(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.DATA_NOT_FOUND));

        for (var image : fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET", petId)) {
            uploader.deleteFile(image.getStoragePath());
        }
        pet.setPhotoUrl(null);
    }
}
