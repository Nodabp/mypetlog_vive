package com.mypetlog.mypetlogapi.repository.loginRepository;

import com.mypetlog.entity.user.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UsersRepository extends JpaRepository<Users, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Users u where u.id=:id")
    Optional<Users> findProfileForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    boolean existsByEmail(String email);
    Optional<Users> findByEmail(String email);
}
