package com.mypetlog.mypetlogadmin.login.security;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.login.loginDto.UserWithRoleDTO;
import com.mypetlog.mypetlogadmin.repository.user.UserAdminRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Log4j2
@Service
@RequiredArgsConstructor
public class CustomAdminUserDetailsService implements UserDetailsService {

    private final UserAdminRepository usersRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        log.info("loadUserByUsername 호출됨: {}", email);

        List<UserWithRoleDTO> result = usersRepository.findUserWithRoles(email);

        if (result.isEmpty()) {
            throw new UsernameNotFoundException("유저를 찾을수 없습니다 : " + email);
        }


        log.info("결과값의 룰셋 확인 : {} ", result.get(0).roleCode());

        Users user = result.get(0).user(); // DTO에서 Users 추출 (현시점 어차피 중복 이메일은 불가함 -> 유니크 변경할것 )

        // 패스워드 체크 (소셜 로그인 계정 혼동 방지 목적)
        String password = user.getPasswordHash();

        if (password == null || password.isBlank()) {
            throw new UsernameNotFoundException("비밀번호가 설정되지 않은 사용자입니다: " + email);
        }

        List<GrantedAuthority> authorities = result.stream()
                .map(dto -> new SimpleGrantedAuthority("ROLE_" + dto.roleCode()))
                .collect(Collectors.toList());

        return User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash())
                .disabled(!user.getEnabled())
                .accountLocked(user.getLocked())
                .authorities(authorities)
                .build();
    }
}

