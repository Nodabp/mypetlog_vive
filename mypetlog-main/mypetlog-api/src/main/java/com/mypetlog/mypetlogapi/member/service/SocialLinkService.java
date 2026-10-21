package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.user.OauthAccount;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.loginRepository.OauthAccountRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SocialLinkService {

    private final UsersRepository usersRepository;
    private final OauthAccountRepository oauthAccountRepository;

    @Transactional
    public Users linkProvider(Long userId, String provider, String providerUserId, String email, String avatarUrl) {
        Users user = usersRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        OauthAccount oauthAccount = oauthAccountRepository
                .findByProviderAndProviderUserIdFetchUser(provider, providerUserId)
                .orElseGet(() -> OauthAccount.builder()
                        .provider(provider)
                        .providerUserId(providerUserId)
                        .emailFromProvider(email)
                        .avatarUrl(avatarUrl)
                        .users(user)
                        .build()
                );

        oauthAccountRepository.save(oauthAccount);

        user.setNickname(user.getNickname() == null ? email.split("@")[0] : user.getNickname());
        user.setProfileImageUrl(avatarUrl);

        return usersRepository.save(user);
    }
}
