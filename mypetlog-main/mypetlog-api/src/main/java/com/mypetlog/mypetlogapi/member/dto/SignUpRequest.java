package com.mypetlog.mypetlogapi.member.dto;

import com.mypetlog.mypetlogapi.pet.dto.PetDTO;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SignUpRequest {

    @NotBlank
    private String email;

    @NotBlank
    private String password;

    @NotBlank
    private String nickname;

    private LocalDate birthDate;
    private String gender;

    private List<AgreementDTO> termsAgreements;

    private AddressDTO address;

    @NotBlank
    private String receiverName;

    @NotBlank
    private String receiverPhone;

    private Boolean isDefault;
    private String deliveryMemo;
}
