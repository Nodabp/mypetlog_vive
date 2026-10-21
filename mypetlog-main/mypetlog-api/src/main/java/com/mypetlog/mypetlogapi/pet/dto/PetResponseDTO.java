package com.mypetlog.mypetlogapi.pet.dto;
import lombok.Data;

import java.time.LocalDate;

@Data
public class PetResponseDTO {
    private Long id;
    private String name;
    private String gender;
    private LocalDate birthDate;
    private String microchipNumber;
    private String notes;
    private String photoUrl;

    // 품종 정보
    private Long breedId;
    private String breedName;
    private String sizeGroup;

    // 종류 정보
    private Long typeId;
    private String typeCode;
    private String typeName;
}
