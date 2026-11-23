package com.mypetlog.mypetlogadmin.global.security;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.auth.dto.UserWithRoleDTO;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomAdminUserDetailsService implements UserDetailsService {

    private final UserAdminRepository usersRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        List<UserWithRoleDTO> result = usersRepository.findUserWithRoles(email);

        if (result.isEmpty()) {
            throw new UsernameNotFoundException("인증 정보를 확인할 수 없습니다.");
        }


        Users user = result.get(0).user();
        if (user == null || user.getId() == null || result.stream().anyMatch(row ->
                row.user() == null || !user.getId().equals(row.user().getId()))) {
            // Never combine another account's authority with the first account's password.
            throw new UsernameNotFoundException("인증 정보를 확인할 수 없습니다.");
        }

        // 패스워드 체크 (소셜 로그인 계정 혼동 방지 목적)
        String password = user.getPasswordHash();

        if (password == null || password.isBlank()) {
            throw new UsernameNotFoundException("인증 정보를 확인할 수 없습니다.");
        }

        List<GrantedAuthority> authorities = result.stream()
                .map(dto -> new SimpleGrantedAuthority("ROLE_" + dto.roleCode()))
                .collect(Collectors.toList());

        return User.builder()
                .username(user.getEmail())
                .password(user.getPasswordHash())
                .disabled(!Boolean.TRUE.equals(user.getEnabled()))
                .accountLocked(!Boolean.FALSE.equals(user.getLocked()))
                .authorities(authorities)
                .build();
    }
}

