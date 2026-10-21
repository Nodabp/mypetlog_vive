package com.mypetlog.mypetlogadmin.repository.user;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.login.loginDto.UserWithRoleDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserAdminRepository extends JpaRepository<Users, Long> {
    @Query("""
                select new com.mypetlog.mypetlogadmin.login.loginDto.UserWithRoleDTO(u, r.code, r.name)
                from Users u
                join UserRole ur on ur.users = u
                join Role r on ur.role = r
                where u.email = :email
            """)
    List<UserWithRoleDTO> findUserWithRoles(@Param("email") String email);

    Optional<Users> findByEmail(@Param("email") String email);

}
