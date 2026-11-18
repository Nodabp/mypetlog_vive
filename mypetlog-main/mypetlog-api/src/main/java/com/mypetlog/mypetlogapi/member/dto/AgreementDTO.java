package com.mypetlog.mypetlogapi.member.dto;

import lombok.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgreementDTO {
    @NotBlank
    private String termCode;
    @NotNull
    private Boolean agreed;
}
