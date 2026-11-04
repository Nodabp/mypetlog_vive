package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.entity.shop.ShopOrder;

public final class OrderPaymentAmount {
    private OrderPaymentAmount() {}
    public static long value(ShopOrder order) {
        var money=order.getTotalAmount();
        if(money==null || money.getAmount()==null || !"KRW".equals(money.getCurrency()))
            throw new CustomException(ErrorCode.INVALID_INPUT);
        try {
            long amount=money.getAmount().longValueExact();
            if(amount<=0) throw new CustomException(ErrorCode.INVALID_INPUT);
            return amount;
        } catch(ArithmeticException exception){throw new CustomException(ErrorCode.INVALID_INPUT);}
    }
}
