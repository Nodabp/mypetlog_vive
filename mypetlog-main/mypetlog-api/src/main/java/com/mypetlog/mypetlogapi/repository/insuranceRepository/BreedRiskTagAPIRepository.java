package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.BreedRiskTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BreedRiskTagAPIRepository extends JpaRepository<BreedRiskTag, Long> {
    @Query("select t from BreedRiskTag t join fetch t.coverageItem c "
            + "where t.breed.id = :breedId and t.deletedAt is null and c.deletedAt is null")
    List<BreedRiskTag> findActiveByBreedId(@Param("breedId") Long breedId);
}
