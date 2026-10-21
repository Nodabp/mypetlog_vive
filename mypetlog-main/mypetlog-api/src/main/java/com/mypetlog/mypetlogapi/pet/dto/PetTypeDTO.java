package com.mypetlog.mypetlogapi.pet.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetTypeDTO {
    private Long typeId;
    private String typeCode;
    private String typeName;
    private List<PetBreedDTO> breeds;
}