package com.mypetlog.mypetlogapi.repository.loginRepository;

import com.mypetlog.entity.user.UserRole;
import com.mypetlog.entity.user.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface UserRoleRepository extends JpaRepository<UserRole, Long> {
    List<UserRole> findByUsersId(Long userId);
    @Query("SELECT CASE WHEN COUNT(ur) > 0 THEN true ELSE false END " +
            "FROM UserRole ur WHERE ur.users = :user AND ur.role.code = 'ADMIN'")
    boolean existsAdminRoleByUser(Users user);
}
