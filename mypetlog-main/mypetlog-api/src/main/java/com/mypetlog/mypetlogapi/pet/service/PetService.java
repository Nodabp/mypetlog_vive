package com.mypetlog.mypetlogapi.pet.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.entity.pet.PetBreed;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.pet.dto.PetDTO;
import com.mypetlog.mypetlogapi.pet.dto.PetResponseDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetBreedAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PetService {

    private final PetAPIRepository petAPIRepository;
    private final PetBreedAPIRepository petBreedAPIRepository;
    private final UsersRepository usersRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader fileUploader;

    // Pet → PetResponseDTO 변환
    private PetResponseDTO toResponseDTO(Pet p) {
        PetResponseDTO dto = new PetResponseDTO();
        dto.setId(p.getId());
        dto.setName(p.getName());
        dto.setGender(p.getGender());
        dto.setBirthDate(p.getBirthDate());
        dto.setMicrochipNumber(p.getMicrochipNumber());
        dto.setNotes(p.getNotes());
        dto.setPhotoUrl(p.getPhotoUrl());

        if (p.getBreed() != null) {
            dto.setBreedId(p.getBreed().getId());
            dto.setBreedName(p.getBreed().getName());
            dto.setSizeGroup(p.getBreed().getSizeGroup());

            if (p.getBreed().getType() != null) {
                dto.setTypeId(p.getBreed().getType().getId());
                dto.setTypeCode(p.getBreed().getType().getCode());
                dto.setTypeName(p.getBreed().getType().getName());
            }
        }
        return dto;
    }

    // 등록 (반환 DTO 포함)
    @Transactional
    public List<PetResponseDTO> registerPetsForUser(Long userId, List<PetDTO> petDTOs) {
        Users user = usersRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        List<Pet> pets = petDTOs.stream().map(dto -> {
            PetBreed breed = petBreedAPIRepository.findById(dto.getBreedId())
                    .orElseThrow(() -> new CustomException(ErrorCode.PET_BREED_NOT_FOUND));
            return Pet.builder()
                    .name(dto.getName())
                    .gender(dto.getGender())
                    .birthDate(dto.getBirthDate())
                    .microchipNumber(dto.getMicrochipNumber())
                    .notes(dto.getNotes())
                    .photoUrl(dto.getPhotoUrl())
                    .owner(user)
                    .breed(breed)
                    .build();
        }).collect(Collectors.toList());

        List<Pet> saved = petAPIRepository.saveAll(pets);
        return saved.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    //조회
    @Transactional(readOnly = true)
    public List<PetResponseDTO> getPetsByUser(Long userId) {
        Users user = usersRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        return petAPIRepository.findAll().stream()
                .filter(p -> p.getOwner().getId().equals(user.getId()))
                .map(this::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PetResponseDTO getPetById(Long petId) {
        Pet pet = petAPIRepository.findById(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));
        return toResponseDTO(pet);
    }

    // 수정
    @Transactional
    public PetResponseDTO updatePet(Long petId, PetDTO dto) {
        Pet pet = petAPIRepository.findById(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));

        if (dto.getName() != null) pet.setName(dto.getName());
        if (dto.getGender() != null) pet.setGender(dto.getGender());
        if (dto.getBirthDate() != null) pet.setBirthDate(dto.getBirthDate());
        if (dto.getMicrochipNumber() != null) pet.setMicrochipNumber(dto.getMicrochipNumber());
        if (dto.getNotes() != null) pet.setNotes(dto.getNotes());
        if (dto.getPhotoUrl() != null) pet.setPhotoUrl(dto.getPhotoUrl());

        if (dto.getBreedId() != null) {
            PetBreed breed = petBreedAPIRepository.findById(dto.getBreedId())
                    .orElseThrow(() -> new CustomException(ErrorCode.PET_BREED_NOT_FOUND));
            pet.setBreed(breed);
        }

        Pet updated = petAPIRepository.save(pet);
        return toResponseDTO(updated);
    }

    // 삭제
    @Transactional
    public void deletePet(Long petId) {
        Pet pet = petAPIRepository.findProfileForUpdate(petId)
                .orElseThrow(() -> new CustomException(ErrorCode.PET_NOT_FOUND));
        petAPIRepository.delete(pet);
        // Check DB constraints before deleting file bytes that cannot be restored.
        petAPIRepository.flush();
        for (var file : fileUploadRepository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET", petId)) {
            fileUploader.deleteFile(file.getStoragePath());
        }
    }
}
