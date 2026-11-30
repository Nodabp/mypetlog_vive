package com.mypetlog.mypetlogadmin.shop.service;

import java.util.Map;

/** Form field errors (field -> message) shown back on the form with status 400. */
public class ShopValidationException extends RuntimeException {
    private final transient Map<String, String> errors;

    public ShopValidationException(Map<String, String> errors) {
        super("validation", null, false, false);
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> errors() {return errors;}
}
