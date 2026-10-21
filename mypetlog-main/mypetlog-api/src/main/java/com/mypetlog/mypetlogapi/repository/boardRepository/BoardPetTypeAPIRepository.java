package com.mypetlog.mypetlogapi.repository.boardRepository;

import com.mypetlog.entity.pet.PetType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardPetTypeAPIRepository extends JpaRepository<PetType, Long> {
}
