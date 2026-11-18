package com.mypetlog.mypetlogapi.repository.petRepository;

import com.mypetlog.entity.pet.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetAPIRepository extends JpaRepository<Pet, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Pet p where p.id=:id")
    java.util.Optional<Pet> findProfileForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
