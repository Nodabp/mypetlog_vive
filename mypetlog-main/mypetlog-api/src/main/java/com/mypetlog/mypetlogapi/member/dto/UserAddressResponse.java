package com.mypetlog.mypetlogapi.member.dto;

import com.mypetlog.entity.user.UserAddress;
import lombok.*;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserAddressResponse {
    private Long id;
    private String city;
    private String state;
    private String street;
    private String zipCode;
    private String country;
    private String receiverName;
    private String receiverPhone;
    private String deliveryMemo;
    private Boolean isDefault;

    public static UserAddressResponse from(UserAddress ua) {
        return UserAddressResponse.builder()
                .id(ua.getId())
                .city(ua.getAddress().getCity())
                .state(ua.getAddress().getState())
                .street(ua.getAddress().getStreet())
                .zipCode(ua.getAddress().getZipCode())
                .country(ua.getAddress().getCountry())
                .receiverName(ua.getReceiverName())
                .receiverPhone(ua.getReceiverPhone())
                .deliveryMemo(ua.getDeliveryMemo())
                .isDefault(ua.getIsDefault())
                .build();
    }
}

