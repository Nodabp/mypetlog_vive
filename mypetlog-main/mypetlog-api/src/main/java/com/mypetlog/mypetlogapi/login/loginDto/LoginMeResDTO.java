package com.mypetlog.mypetlogapi.login.loginDto;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.jwt.JwtResponseDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LoginMeResDTO {
    /* /me 응답용 dto */
    private Users user;
    private JwtResponseDTO accessToken;
}
