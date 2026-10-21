package com.mypetlog.mypetlogapi.repository.loginRepository;

import aj.org.objectweb.asm.commons.Remapper;
import com.mypetlog.entity.user.UserAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserAddressRepository extends JpaRepository<UserAddress, Long> {
    List<UserAddress> findByUserId(Long userId);
    Optional<UserAddress> findByUserIdAndIsDefaultTrue(Long userId);
    Optional<UserAddress> findByIdAndUser_Id(Long addressId, Long userId);
    @Modifying
    @Query("update UserAddress ua set ua.isDefault = false where ua.user.id = :userId and ua.isDefault = true")
    void clearDefaultByUser(Long userId);
    Optional<UserAddress> findFirstByUserId(Long userId);
}

