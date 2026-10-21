package com.mypetlog.mypetlogapi.login.security.oAuth2;

import com.mypetlog.entity.user.Users;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Getter
public class CustomOAuth2User implements OAuth2User {

    private final Long id;
    private final String email;
    private final String nickname;
    private final String provider;
    private final String providerUserId;

    private final Map<String, Object> attributes;


    public CustomOAuth2User(Long id,
                            String email,
                            String nickname,
                            String provider,
                            String providerUserId,
                            Map<String, Object> attributes


    ) {
        this.id = id;
        this.email = email;
        this.nickname = nickname;
        this.provider = provider;
        this.attributes = attributes;
        this.providerUserId = providerUserId;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
        // 추후: 권한 필드를 Users 엔티티에 추가하고 동적으로 처리 가능
    }

    @Override
    public String getName() {// 여기서는 email을 name으로 사용
        return email;
    }

}