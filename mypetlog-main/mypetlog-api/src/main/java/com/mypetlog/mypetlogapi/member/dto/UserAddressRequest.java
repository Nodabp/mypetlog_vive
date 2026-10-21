package com.mypetlog.mypetlogapi.member.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserAddressRequest {
    private String city;
    private String state;
    private String street;
    private String zipCode;
    private String country;
    private String receiverName;
    private String receiverPhone;
    private String deliveryMemo;
    private Boolean isDefault;
}
