package com.mypetlog.mypetlogapi.pet.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.pet.dto.PetTypeDTO;
import com.mypetlog.mypetlogapi.pet.service.PetTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "PetType API", description = "펫 타입 및 품종 조회 API")
@RestController
@RequestMapping("/api/pet-types")
@RequiredArgsConstructor
public class PetTypeController {
    private final PetTypeService petTypeService;

    @PreAuthorize("permitAll()")
    @Operation(summary = "펫 타입과 품종 조회", description = "모든 펫 타입과 그에 속한 품종 리스트를 조회합니다.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<PetTypeDTO>>> getAllPetTypesWithBreeds() {
        List<PetTypeDTO> petTypes = petTypeService.getAllPetTypesWithBreeds();
        return ResponseEntity.ok(ApiResponse.success(petTypes));
    }
}