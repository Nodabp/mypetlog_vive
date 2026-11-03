package com.mypetlog.mypetlogapi.pet.controller;

import com.mypetlog.common.core.error.*;
import com.mypetlog.mypetlogapi.member.controller.MemberOwnership;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PetOwnership {
    private final MemberOwnership members;
    private final PetAPIRepository pets;
    @Transactional(readOnly=true)
    public void requireOwner(Authentication authentication,Long petId) {
        if(authentication==null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken)
            throw new CustomException(ErrorCode.UNAUTHORIZED);
        var pet=pets.findById(petId).orElseThrow(()->new CustomException(ErrorCode.PET_NOT_FOUND));
        members.requireOwner(authentication,pet.getOwner().getId());
    }
}
