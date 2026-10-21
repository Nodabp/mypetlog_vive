package com.mypetlog.mypetlogapi.member.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddressDTO {

    private String country;
    private String state;

    @NotBlank
    private String city;

    @NotBlank
    private String street;

    private String zipCode;

    private String detail;
}
