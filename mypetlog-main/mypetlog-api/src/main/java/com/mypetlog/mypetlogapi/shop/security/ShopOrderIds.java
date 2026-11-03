package com.mypetlog.mypetlogapi.shop.security;

import com.mypetlog.common.core.error.*;

public final class ShopOrderIds {
    private ShopOrderIds() {}
    public static Long parse(String value) {
        if(value==null || !value.matches("(?:mypetlog1234567890_)?[1-9][0-9]*"))
            throw new CustomException(ErrorCode.INVALID_INPUT);
        String number=value.startsWith("mypetlog1234567890_") ? value.substring("mypetlog1234567890_".length()) : value;
        try{return Long.valueOf(number);}catch(NumberFormatException ex){throw new CustomException(ErrorCode.INVALID_INPUT);}
    }
}
