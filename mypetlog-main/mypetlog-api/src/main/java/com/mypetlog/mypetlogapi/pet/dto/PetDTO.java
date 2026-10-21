package com.mypetlog.mypetlogapi.pet.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PetDTO {
    private String name;
    private String gender;
    private LocalDate birthDate;
    private String microchipNumber;
    private String notes;
    private String photoUrl;
    private Long breedId;
}
