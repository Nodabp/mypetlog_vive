package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.support.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopVendorAdminRepository extends JpaRepository<Vendor, Long> {
    List<Vendor> findByTypeAndApprovedTrueAndDeletedAtIsNullOrderByNameAsc(String type);
}
