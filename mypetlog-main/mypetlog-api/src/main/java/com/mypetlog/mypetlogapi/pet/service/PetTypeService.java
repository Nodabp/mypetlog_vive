package com.mypetlog.mypetlogapi.pet.service;

import com.mypetlog.entity.pet.PetType;
import com.mypetlog.mypetlogapi.pet.dto.PetBreedDTO;
import com.mypetlog.mypetlogapi.pet.dto.PetTypeDTO;
import com.mypetlog.mypetlogapi.repository.petRepository.PetBreedAPIRepository;
import com.mypetlog.mypetlogapi.repository.petRepository.PetTypeAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PetTypeService {

    private final PetTypeAPIRepository petTypeAPIRepository;
    private final PetBreedAPIRepository petBreedAPIRepository;

    @Transactional(readOnly = true)
    public List<PetTypeDTO> getAllPetTypesWithBreeds() {
        List<PetType> types = petTypeAPIRepository.findAll();

        return types.stream().map(type -> {
            List<PetBreedDTO> breedDTOs = petBreedAPIRepository.findByTypeId(type.getId())
                    .stream()
                    .map(b -> new PetBreedDTO(b.getId(), b.getName(), b.getSizeGroup()))
                    .toList();

            return new PetTypeDTO(
                    type.getId(),
                    type.getCode(),
                    type.getName(),
                    breedDTOs
            );
        }).toList();
    }
}