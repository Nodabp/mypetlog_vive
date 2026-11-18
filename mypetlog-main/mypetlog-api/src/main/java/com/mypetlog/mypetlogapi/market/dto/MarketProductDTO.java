package com.mypetlog.mypetlogapi.market.dto;

import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import lombok.*;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketProductDTO {
    private Long id;
    private Long sellerId;
    private String sellerName;
    @NotBlank @Size(max=150)
    private String title;
    @Size(max=4000)
    private String description;
    @NotNull @DecimalMin("0") @Digits(integer=15,fraction=4)
    private BigDecimal price;
    @Pattern(regexp="NEW|LIKE_NEW|USED")
    private String conditionGrade;
    @Pattern(regexp="ACTIVE|RESERVED|SOLD|HIDDEN")
    private String status;      // ACTIVE, RESERVED, SOLD, HIDDEN
    @Size(max=255)
    private String thumbnailUrl;
}