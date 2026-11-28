package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.InsuranceProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InsuranceProductAPIRepository extends JpaRepository<InsuranceProduct, Long> {
    Optional<InsuranceProduct> findByIdAndDeletedAtIsNull(Long id);
}
