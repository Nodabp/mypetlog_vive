package com.mypetlog.mypetlogapi.repository.loginRepository;

import aj.org.objectweb.asm.commons.Remapper;
import com.mypetlog.entity.user.AuthToken;
import com.mypetlog.entity.user.Users;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AuthTokenAPIRepository extends JpaRepository<AuthToken,Long> {
    Optional<AuthToken> findByUsersAndProvider(Users users, String provider);
    Optional<AuthToken> findByAccessToken(String accessToken);
    Optional<AuthToken> findByUsers(Users users);
    List<AuthToken> findAllByUsers(Users users);

}