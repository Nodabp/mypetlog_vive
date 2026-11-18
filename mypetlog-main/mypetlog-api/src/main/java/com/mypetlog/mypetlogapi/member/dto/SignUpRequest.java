package com.mypetlog.mypetlogapi.member.dto;

import com.mypetlog.mypetlogapi.pet.dto.PetDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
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
    @Email
    @Size(max = 120)
    private String email;

    @NotBlank
    private String password;

    @NotBlank
    @Size(max = 60)
    private String nickname;

    private LocalDate birthDate;
    private String gender;

    @NotEmpty
    @Valid
    private List<AgreementDTO> termsAgreements;

    @Valid
    private AddressDTO address;

    @NotBlank
    private String receiverName;

    @NotBlank
    private String receiverPhone;

    private Boolean isDefault;
    private String deliveryMemo;
}
