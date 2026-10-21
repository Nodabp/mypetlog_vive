package com.mypetlog.mypetlogapi.pet.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PetBreedDTO {
    private Long breedId;
    private String name;
    private String sizeGroup;
}
