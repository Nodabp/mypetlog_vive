package com.mypetlog.mypetlogapi.repository.petRepository;

import com.mypetlog.entity.pet.PetType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetTypeAPIRepository extends JpaRepository<PetType, Long> {
}
