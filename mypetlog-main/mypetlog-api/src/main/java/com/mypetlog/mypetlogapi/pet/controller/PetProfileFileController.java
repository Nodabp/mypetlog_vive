package com.mypetlog.mypetlogapi.pet.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.pet.service.PetProfileFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/pets/profile/files")
@RequiredArgsConstructor
@Tag(name = "Pet Profile File API", description = "펫 이미지 업로드/삭제 API")
public class PetProfileFileController {

    private final PetProfileFileService petProfileFileService;
    private final PetOwnership ownership;

    @Operation(summary = "펫 이미지 업로드", description = "펫 이미지를 업로드합니다.")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<String>> uploadPetImage(
            @RequestParam Long petId,
            @RequestPart("file") MultipartFile file,Authentication authentication) {
        ownership.requireOwner(authentication,petId);

        String uploadedPath = petProfileFileService.uploadPetImage(petId, file);
        return ResponseEntity.ok(ApiResponse.success(uploadedPath));
    }

    @Operation(summary = "펫 이미지 삭제", description = "펫 이미지를 삭제합니다.")
    @DeleteMapping("/delete")
    public ResponseEntity<ApiResponse<Void>> deletePetImage(@RequestParam Long petId,Authentication authentication) {
        ownership.requireOwner(authentication,petId);
        petProfileFileService.deletePetImage(petId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
