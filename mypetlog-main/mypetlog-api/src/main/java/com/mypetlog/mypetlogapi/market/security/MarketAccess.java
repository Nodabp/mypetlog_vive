package com.mypetlog.mypetlogapi.market.security;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.member.controller.MemberOwnership;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import com.mypetlog.mypetlogapi.repository.marketRepository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component @RequiredArgsConstructor @Transactional(readOnly=true)
public class MarketAccess {
    private final MemberOwnership members;
    private final UserAPIRepository users;
    private final UserRoleRepository roles;
    private final MarketProductAPIRepository products;
    private final MarketTransactionAPIRepository transactions;
    public Users user(Authentication authentication) {
        return users.findById(members.currentUserId(authentication))
                .orElseThrow(()->new CustomException(ErrorCode.UNAUTHORIZED));
    }
    public void visible(Authentication authentication, Long productId) {
        var product=products.findById(productId).orElseThrow(()->new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        if(product.getStatus()!=com.mypetlog.entity.market.MarketProduct.Status.HIDDEN) return;
        if(authentication==null || !authentication.isAuthenticated() || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)
            throw new CustomException(ErrorCode.PRODUCT_NOT_FOUND);
        Users actor=user(authentication);
        if(!product.getSeller().getId().equals(actor.getId()) && !roles.existsAdminRoleByUser(actor))
            throw new CustomException(ErrorCode.PRODUCT_NOT_FOUND);
    }
    public void requireSeller(Authentication authentication, Long productId) {
        Users actor=user(authentication);
        var product=products.findById(productId).orElseThrow(()->new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        if(!product.getSeller().getId().equals(actor.getId()) && !roles.existsAdminRoleByUser(actor))
            throw new CustomException(ErrorCode.NO_PERMISSION);
    }
    public void requireTransactionParty(Authentication authentication, Long transactionId) {
        Users actor=user(authentication);
        var transaction=transactions.findById(transactionId).orElseThrow(()->new CustomException(ErrorCode.TRANSACTION_NOT_FOUND));
        if(!transaction.getBuyer().getId().equals(actor.getId())
                && !transaction.getProduct().getSeller().getId().equals(actor.getId())
                && !roles.existsAdminRoleByUser(actor)) throw new CustomException(ErrorCode.NO_PERMISSION);
    }
}
