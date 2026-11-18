package com.mypetlog.mypetlogapi.shop.security;

import com.mypetlog.common.core.error.*;
import com.mypetlog.mypetlogapi.member.controller.MemberOwnership;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class ShopOwnership {
    private final MemberOwnership members;
    private final ShopOrderAPIRepository orders;
    private final ShopCartItemAPIRepository carts;
    private final ShopReviewAPIRepository reviews;

    public void user(Authentication authentication, Long requestedUserId) {
        Long actor=members.currentUserId(authentication);
        positive(requestedUserId);
        owner(actor,requestedUserId);
    }
    public void order(Authentication authentication, Long orderId) {
        Long actor=members.currentUserId(authentication);
        positive(orderId);
        var order=orders.findById(orderId).orElseThrow(()->new CustomException(ErrorCode.NOT_FOUND));
        owner(actor,order.getUsers().getId());
    }
    public void cart(Authentication authentication, Long cartId) {
        Long actor=members.currentUserId(authentication);
        positive(cartId);
        var cart=carts.findById(cartId).orElseThrow(()->new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        owner(actor,cart.getUsers().getId());
    }
    public void review(Authentication authentication, Long reviewId) {
        Long actor=members.currentUserId(authentication);
        positive(reviewId);
        var review=reviews.findById(reviewId).orElseThrow(()->new CustomException(ErrorCode.NOT_FOUND));
        owner(actor,review.getOrderItem().getOrder().getUsers().getId());
    }
    private void positive(Long id) {if(id==null || id<=0)throw new CustomException(ErrorCode.INVALID_INPUT);}
    private void owner(Long actor,Long owner) {if(!actor.equals(owner))throw new CustomException(ErrorCode.NO_PERMISSION);}
}
