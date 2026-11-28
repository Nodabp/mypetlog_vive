package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.CoverageItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CoverageItemAPIRepository extends JpaRepository<CoverageItem, Long> {
    List<CoverageItem> findByCodeInAndDeletedAtIsNull(Collection<String> codes);
    Optional<CoverageItem> findByIdAndDeletedAtIsNull(Long id);
    List<CoverageItem> findByDeletedAtIsNullOrderByIdAsc();
}
