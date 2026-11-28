package com.mypetlog.mypetlogadmin.repository.insuranceRepository;

import com.mypetlog.entity.insurance.CoverageItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoverageItemAdminRepository extends JpaRepository<CoverageItem, Long> {
    List<CoverageItem> findByDeletedAtIsNullOrderByIdAsc();
}
