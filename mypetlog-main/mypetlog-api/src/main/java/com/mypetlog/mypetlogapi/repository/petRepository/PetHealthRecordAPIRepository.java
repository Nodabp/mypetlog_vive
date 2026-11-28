package com.mypetlog.mypetlogapi.repository.petRepository;

import com.mypetlog.entity.pet.PetHealthRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PetHealthRecordAPIRepository extends JpaRepository<PetHealthRecord, Long> {
    /** Records of one pet since a date, for the insurance guide's server-side keyword matching. */
    @Query("select r from PetHealthRecord r where r.pet.id = :petId and r.deletedAt is null and r.visitDate >= :since")
    List<PetHealthRecord> findActiveByPetIdSince(@Param("petId") Long petId, @Param("since") LocalDate since);
}
