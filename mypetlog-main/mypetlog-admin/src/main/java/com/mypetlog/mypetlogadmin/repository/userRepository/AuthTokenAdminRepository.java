package com.mypetlog.mypetlogadmin.repository.userRepository;

import com.mypetlog.entity.user.AuthToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthTokenAdminRepository extends JpaRepository<AuthToken, Long> {

    @Query("select count(t) from AuthToken t where t.users.id = :userId and (t.revoked = false or t.revoked is null)")
    long countActive(@Param("userId") Long userId);

    /**
     * Revokes every API token of the member. The API's JWT filter, refresh and STOMP handshake all reject
     * revoked tokens, so this ends existing sessions immediately.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AuthToken t set t.revoked = true where t.users.id = :userId and (t.revoked = false or t.revoked is null)")
    int revokeAll(@Param("userId") Long userId);
}
