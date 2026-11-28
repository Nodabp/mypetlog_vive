package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.CoverageItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CoverageItemAPIRepository extends JpaRepository<CoverageItem, Long> {
    List<CoverageItem> findByCodeInAndDeletedAtIsNull(Collection<String> codes);
}
