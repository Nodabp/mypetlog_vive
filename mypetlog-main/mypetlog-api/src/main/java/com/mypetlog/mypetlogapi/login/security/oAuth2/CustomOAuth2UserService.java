package com.mypetlog.mypetlogapi.login.security.oAuth2;

import com.mypetlog.entity.user.OauthAccount;
import com.mypetlog.entity.user.Role;
import com.mypetlog.entity.user.UserRole;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.loginRepository.OauthAccountRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.RoleRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserRoleRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;


import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final UserAPIRepository userRepository;
    private final OauthAccountRepository oauthAccountRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;

    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

        /* 1. 리퀘스트 캐치 및 값 코딩. */
        OAuth2User oauth2User = super.loadUser(userRequest);

        String provider = userRequest.getClientRegistration().getRegistrationId(); // "google", "kakao"
        Map<String, Object> attributes = oauth2User.getAttributes();

        String providerUserId = extractProviderUserId(provider, attributes);
        String email = extractEmail(provider, attributes);
        String avatarUrl = extractAvatarUrl(provider, attributes);


        /* 2. 조회 및 검증 */

        OauthAccount oauthAccount = oauthAccountRepository
                .findByProviderAndProviderUserIdFetchUser(provider, providerUserId)
                .orElseGet(() -> createOrLinkUser(provider, providerUserId, email, avatarUrl));

        // CustomOAuth2User 반환.
        return new CustomOAuth2User(
                oauthAccount.getId(),
                oauthAccount.getUsers().getEmail(),
                oauthAccount.getUsers().getNickname(),
                provider,
                providerUserId,
                attributes
        );
    }

    @Transactional
    protected OauthAccount createOrLinkUser(String provider, String providerUserId
            , String email, String avatarUrl) {
        // 1. Users 존재 여부 체크
        Users user = userRepository.findByEmail(email).orElseGet(() -> {
            Users newUser = Users.builder()
                    .email(email)
                    .nickname(generateNickname(email))
                    .enabled(true)
                    .locked(false)
                    .build();
            userRepository.save(newUser);

            // 기본 ROLE 부여
            Role defaultRole = roleRepository.findByCode("USER")
                    .orElseThrow(() -> new IllegalStateException("기본 ROLE 없음"));
            userRoleRepository.save(UserRole.builder().users(newUser).role(defaultRole).build());

            return newUser;
        });

        // 2. OauthAccount 생성
        OauthAccount oauthAccount = OauthAccount.builder()
                .provider(provider)
                .providerUserId(providerUserId)
                .emailFromProvider(email)
                .avatarUrl(avatarUrl)
                .users(user)
                .build();

        return oauthAccountRepository.save(oauthAccount);
    }

    private String extractProviderUserId(String provider, Map<String, Object> attributes) {
        return switch (provider) {
            case "kakao" -> String.valueOf(attributes.get("id"));
            case "google" -> (String) attributes.get("sub");
            default -> throw new IllegalArgumentException("Unsupported provider: " + provider);
        };
    }

    private String extractEmail(String provider, Map<String, Object> attributes) {
        /* 이메일 가져오기 */
        return switch (provider) {
            case "kakao" -> {
                Map<String, Object> kakaoAccount = (Map<String, Object>) attributes.get("kakao_account");
                yield (String) kakaoAccount.get("email"); // yield 는 return 처럼 값을 반환 함
            }
            case "google" -> (String) attributes.get("email");
            default -> null;
        };
    }


    private String extractAvatarUrl(String provider, Map<String, Object> attributes) {
        /* 프로필 이미지 경로 담기는 url */
        return switch (provider) {
            case "kakao" -> {
                Map<String, Object> profile = (Map<String, Object>) ((Map<String, Object>) attributes.get("kakao_account")).get("profile");
                yield (String) profile.get("profile_image_url");
            }
            case "google" -> (String) attributes.get("picture");
            default -> null;
        };
    }

    private String generateNickname(String email) {
        /* 닉네임 */
        String base = email != null ? email.split("@")[0] : "user";
        String randomSuffix = UUID.randomUUID().toString().substring(0, 8);
        return base + "_" + randomSuffix;
    }
}