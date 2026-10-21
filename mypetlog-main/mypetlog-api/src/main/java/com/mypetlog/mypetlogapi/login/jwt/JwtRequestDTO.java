package com.mypetlog.mypetlogapi.login.jwt;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class JwtRequestDTO {

    @Schema(description = "Refresh Token 값", example = "eyJhbGciOiJIUzI1NiIsInR5cCI6...")
    private String refreshToken;
}
