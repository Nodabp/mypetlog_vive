package com.mypetlog.mypetlogapi.pet.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

@Data
public class PetDTO {
    @NotBlank @Size(max=100) private String name;
    @NotBlank @Pattern(regexp="MALE|FEMALE|UNKNOWN") private String gender;
    @NotNull @PastOrPresent private LocalDate birthDate;
    @Size(max=100) private String microchipNumber;
    @Size(max=255) private String notes;
    @Size(max=255) private String photoUrl;
    @NotNull @Positive private Long breedId;
}
