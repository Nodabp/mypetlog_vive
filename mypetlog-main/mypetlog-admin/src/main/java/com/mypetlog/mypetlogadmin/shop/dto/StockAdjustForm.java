package com.mypetlog.mypetlogadmin.shop.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RESTOCK must be positive, DAMAGE negative, AUDIT either sign. |delta| is 1..100000. */
@Getter
@Setter
@NoArgsConstructor
public class StockAdjustForm {
    public enum Reason {RESTOCK, AUDIT, DAMAGE}

    private Reason reason;
    private Integer delta;
}
