package com.mypetlog.mypetlogadmin.repository.user;

import com.mypetlog.entity.user.UserAddress;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAdminAddressRepository extends JpaRepository<UserAddress, Long> {
}
