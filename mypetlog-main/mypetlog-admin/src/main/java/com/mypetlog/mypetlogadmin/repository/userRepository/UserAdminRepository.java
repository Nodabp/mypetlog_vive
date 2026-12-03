package com.mypetlog.mypetlogadmin.repository.userRepository;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.auth.dto.UserWithRoleDTO;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserAdminRepository extends JpaRepository<Users, Long>, JpaSpecificationExecutor<Users> {
    @Query("""
                select new com.mypetlog.mypetlogadmin.auth.dto.UserWithRoleDTO(u, r.code, r.name)
                from Users u
                join UserRole ur on ur.users = u
                join Role r on ur.role = r
                where u.email = :email
            """)
    List<UserWithRoleDTO> findUserWithRoles(@Param("email") String email);

    Optional<Users> findByEmail(@Param("email") String email);

    /** Row lock for account status changes, so two administrators cannot interleave lock/unlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Users u where u.id = :id and u.deletedAt is null")
    Optional<Users> findForUpdate(@Param("id") Long id);

    /** [userId, roleCode] pairs for the given users. */
    @Query("select ur.users.id, r.code from UserRole ur join ur.role r where ur.users.id in :ids and ur.deletedAt is null order by r.code")
    List<Object[]> findRoleCodes(@Param("ids") Collection<Long> ids);
}
