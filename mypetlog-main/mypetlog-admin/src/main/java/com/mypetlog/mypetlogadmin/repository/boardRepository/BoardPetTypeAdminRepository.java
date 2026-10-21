package com.mypetlog.mypetlogadmin.repository.boardRepository;

import com.mypetlog.entity.pet.PetType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardPetTypeAdminRepository extends JpaRepository<PetType, Long> {
}
