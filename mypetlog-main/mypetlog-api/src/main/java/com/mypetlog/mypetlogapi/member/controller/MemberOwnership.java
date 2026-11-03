package com.mypetlog.mypetlogapi.member.controller;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberOwnership {
    private final UserAPIRepository users;

    public void requireOwner(Authentication authentication, Long userId) {
        if (!currentUserId(authentication).equals(userId)) throw new CustomException(ErrorCode.NO_PERMISSION);
    }

    public Long currentUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new CustomException(ErrorCode.UNAUTHORIZED);
        }
        var user = users.findByEmail(authentication.getName())
                .orElseThrow(() -> new CustomException(ErrorCode.UNAUTHORIZED));
        return user.getId();
    }
}
