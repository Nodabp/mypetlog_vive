package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderInventory {
    private final ShopOrderItemAPIRepository items;
    private final ShopProductAPIRepository products;
    private final ShopStockHistoryAPIRepository history;
    private final EntityManager em;
    public record Allocation(ShopProduct product,int quantity) {}

    public String snapshotHash(Long orderId) {
        var quantities=new TreeMap<Long,Integer>();
        try {for(var item:items.findByOrderId(orderId)) {
            if(item.getProduct()==null || item.getQuantity()==null || item.getQuantity()<=0) throw new CustomException(ErrorCode.INVALID_INPUT);
            quantities.merge(item.getProduct().getId(),item.getQuantity(),Math::addExact);
        }} catch(ArithmeticException exception){throw new CustomException(ErrorCode.INVALID_INPUT);}
        var canonical=new StringBuilder();quantities.forEach((id,quantity)->canonical.append(id).append(':').append(quantity).append(';'));
        if(quantities.isEmpty()) throw new CustomException(ErrorCode.INVALID_INPUT);
        try {return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }

    public void hold(ShopOrder order,List<Allocation> allocations) {
        if(!history.findByReasonAndChangedBy_Id("HOLD_"+order.getId(),order.getUsers().getId()).isEmpty()) throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
        for(var allocation:allocations) {
            allocation.product().setStock(Math.subtractExact(allocation.product().getStock(),allocation.quantity()));
            history.save(ShopStockHistory.builder().product(allocation.product()).changeQty(-allocation.quantity())
                    .reason("HOLD_"+order.getId()).changedBy(order.getUsers()).build());
        }
    }

    public void finishHold(ShopOrder order,List<Allocation> allocations,boolean paid) {
        var holds=history.findByReasonAndChangedBy_Id("HOLD_"+order.getId(),order.getUsers().getId());
        if(holds.size()!=allocations.size()) throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
        for(var allocation:allocations) {
            var matches=holds.stream().filter(h->h.getProduct().getId().equals(allocation.product().getId())).toList();
            if(matches.size()!=1 || matches.get(0).getChangeQty()!=-allocation.quantity()) throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
        }
        for(var allocation:allocations) {
            var hold=holds.stream().filter(h->h.getProduct().getId().equals(allocation.product().getId())).findFirst().orElseThrow();
            hold.setReason((paid?"ORDER_":"RELEASED_")+order.getId());
            if(!paid) {
                allocation.product().setStock(Math.addExact(allocation.product().getStock(),allocation.quantity()));
                history.save(ShopStockHistory.builder().product(allocation.product()).changeQty(allocation.quantity())
                        .reason("RELEASE_"+order.getId()).changedBy(order.getUsers()).build());
            }
        }
    }

    public List<Allocation> lock(Long orderId,boolean payment) {
        var quantities=new TreeMap<Long,Integer>();
        try {
            for(var item:items.findByOrderId(orderId)) {
                if(item.getProduct()==null || item.getQuantity()==null || item.getQuantity()<=0)
                    throw new CustomException(ErrorCode.INVALID_INPUT);
                quantities.merge(item.getProduct().getId(),item.getQuantity(),Math::addExact);
            }
            if(quantities.isEmpty()) throw new CustomException(ErrorCode.INVALID_INPUT);
            var result=new ArrayList<Allocation>();
            for(var entry:quantities.entrySet()) {
                var product=products.findForStockUpdate(entry.getKey()).orElseThrow(()->new CustomException(ErrorCode.NOT_FOUND));
                em.refresh(product,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                if(product.getStock()==null || product.getStock()<0) throw new CustomException(ErrorCode.INVALID_INPUT);
                if(payment && (!Boolean.TRUE.equals(product.getActive()) || product.getStock()<entry.getValue()))
                    throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);
                if(!payment) Math.addExact(product.getStock(),entry.getValue());
                result.add(new Allocation(product,entry.getValue()));
            }
            return result;
        } catch(ArithmeticException exception){throw new CustomException(ErrorCode.INVALID_INPUT);}
    }

    public void apply(ShopOrder order,List<Allocation> allocations,boolean payment) {
        for(var allocation:allocations) {
            int change=payment?-allocation.quantity():allocation.quantity();
            allocation.product().setStock(Math.addExact(allocation.product().getStock(),change));
            history.save(ShopStockHistory.builder().product(allocation.product()).changeQty(change)
                    .reason(payment?"ORDER":"REFUND").changedBy(order.getUsers()).build());
        }
    }
}
