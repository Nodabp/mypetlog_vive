package com.mypetlog.mypetlogapi.member.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgreementDTO {
    private String termCode;
    private Boolean agreed;
}
