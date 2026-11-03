package com.mypetlog.mypetlogapi.pet.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.pet.dto.PetDTO;
import com.mypetlog.mypetlogapi.pet.dto.PetResponseDTO;
import com.mypetlog.mypetlogapi.pet.service.PetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.Authentication;
import com.mypetlog.mypetlogapi.member.controller.MemberOwnership;

@RestController
@RequestMapping("/api/user/pets")
@RequiredArgsConstructor
@Tag(name = "User Pets API", description = "사용자 반려동물 관리 API")
public class PetController {

    private final PetService petService;
    private final MemberOwnership members;
    private final PetOwnership ownership;

    @Operation(summary = "사용자 반려동물 조회", description = "해당 사용자의 모든 반려동물을 조회합니다. Pet + Breed + Type 정보 포함")
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<PetResponseDTO>> getPets(@PathVariable Long userId,Authentication authentication) {
        members.requireOwner(authentication,userId);
        List<PetResponseDTO> pets = petService.getPetsByUser(userId);
        return ResponseEntity.ok(pets);
    }

    @Operation(summary = "펫 ID별 조회", description = "특정 펫 ID로 반려동물 정보를 조회합니다.")
    @GetMapping("/{petId}")
    public ResponseEntity<ApiResponse<PetResponseDTO>> getPetById(@PathVariable Long petId,Authentication authentication) {
        ownership.requireOwner(authentication,petId);
        PetResponseDTO pet = petService.getPetById(petId);
        return ResponseEntity.ok(ApiResponse.success(pet));
    }

    @Operation(summary = "반려동물 등록", description = "사용자에게 새로운 반려동물을 등록합니다. 등록 후 PetResponseDTO 반환")
    @PostMapping("/{userId}")
    public ResponseEntity<List<PetResponseDTO>> addPets(@PathVariable Long userId,
                                                        @NotEmpty @Valid @RequestBody List<@NotNull @Valid PetDTO> petDTOList,Authentication authentication) {
        members.requireOwner(authentication,userId);
        List<PetResponseDTO> pets = petService.registerPetsForUser(userId, petDTOList);
        return ResponseEntity.ok(pets);
    }

    @Operation(summary = "반려동물 수정", description = "등록된 반려동물 정보를 수정합니다. 수정 후 PetResponseDTO 반환")
    @PutMapping("/{petId}")
    public ResponseEntity<PetResponseDTO> updatePet(@PathVariable Long petId,
                                                    @Valid @RequestBody PetDTO petDTO,Authentication authentication) {
        ownership.requireOwner(authentication,petId);
        PetResponseDTO updatedPet = petService.updatePet(petId, petDTO);
        return ResponseEntity.ok(updatedPet);
    }

    @Operation(summary = "반려동물 삭제", description = "등록된 반려동물을 삭제합니다.")
    @DeleteMapping("/{petId}")
    public ResponseEntity<String> deletePet(@PathVariable Long petId,Authentication authentication) {
        ownership.requireOwner(authentication,petId);
        petService.deletePet(petId);
        return ResponseEntity.ok("삭제 완료");
    }
}
