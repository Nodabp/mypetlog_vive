package com.mypetlog.mypetlogapi.repository.petRepository;

import com.mypetlog.entity.pet.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetAPIRepository extends JpaRepository<Pet, Long> {
}