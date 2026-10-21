package com.mypetlog.mypetlogapi.login.loginDto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LoginRequestDTO {

    @Schema(description = "이메일(아이디)", example = "email")
    private String username; // 아이디에 해당함.

    @Schema(description = "비밀번호", example = "1234")
    private String password;

    @Schema(description = "리멤버미 조건")
    private boolean rememberMe;
}
