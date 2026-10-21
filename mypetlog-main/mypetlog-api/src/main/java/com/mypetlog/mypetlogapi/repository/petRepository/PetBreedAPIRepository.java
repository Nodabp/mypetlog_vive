package com.mypetlog.mypetlogapi.repository.petRepository;

import com.mypetlog.entity.pet.PetBreed;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PetBreedAPIRepository extends JpaRepository<PetBreed, Long> {
    List<PetBreed> findByTypeId(Long typeId);
}
