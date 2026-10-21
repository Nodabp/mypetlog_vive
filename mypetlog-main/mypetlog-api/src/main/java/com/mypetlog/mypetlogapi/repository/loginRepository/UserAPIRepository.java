package com.mypetlog.mypetlogapi.repository.loginRepository;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.login.loginDto.UserWithRoleDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserAPIRepository extends JpaRepository<Users, Long> {

    @Query("""
                select r.code from Role r
                join UserRole ur on ur.role = r
                join Users u on ur.users = u
                where u.email = :email
            """)
    List<String> findRoleCodesByEmail(@Param("email") String email); // 이메일로 코드 찾기

    @Query("""
                select new com.mypetlog.mypetlogapi.login.loginDto.UserWithRoleDTO(u, r.code, r.name)
                from Users u
                join UserRole ur on ur.users = u
                join Role r on ur.role = r
                where u.email = :email
            """)
    List<UserWithRoleDTO> findUserWithRoles(@Param("email") String email);

    Optional<Users> findByEmail(@Param("email") String email);

}
