package com.mypetlog.mypetlogapi.repository.loginRepository;

import com.mypetlog.entity.user.OauthAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface OauthAccountRepository extends JpaRepository<OauthAccount, Long> {
    Optional<OauthAccount> findByProviderAndProviderUserId(String provider, String providerUserId);

    @Query("""
            select oa from OauthAccount oa
            join fetch oa.users
            where oa.provider = :provider
            and oa.providerUserId = :pid
            """)
    Optional<OauthAccount> findByProviderAndProviderUserIdFetchUser(String provider, String pid);

}
