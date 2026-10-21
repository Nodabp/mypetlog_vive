package com.mypetlog.mypetlogapi.login.security;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.loginDto.UserWithRoleDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Log4j2
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserAPIRepository usersRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.info("loadUserByUsername 호출됨: {}", email);
        List<UserWithRoleDTO> result = usersRepository.findUserWithRoles(email);

        if (result.isEmpty()) {
            throw new UsernameNotFoundException("User not found: " + email);
        } // 나중에 이관 고려..

        Users user = result.get(0).user(); // DTO에서 Users 추출

        List<GrantedAuthority> authorities = result.stream()
                .map(dto -> new SimpleGrantedAuthority("ROLE_" + dto.roleCode()))
                .collect(Collectors.toList());

        return User.builder()
                .username(user.getEmail())
                .password(Optional.ofNullable(user.getPasswordHash()).orElse("")) // null-safe
                .disabled(!user.getEnabled())
                .accountLocked(user.getLocked())
                .authorities(authorities)
                .build();
    }
}

