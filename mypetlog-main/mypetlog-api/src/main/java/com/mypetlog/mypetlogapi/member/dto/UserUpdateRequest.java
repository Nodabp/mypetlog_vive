package com.mypetlog.mypetlogapi.member.dto;

import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class UserUpdateRequest {
    private Long userId;
    private String nickname;
    private String email;
    private String gender;
    private String birthDate;
    private String profileImageUrl;
    private String currentPassword;
    private String newPassword;

    private String city;
    private String country;
    private String state;
    private String street;
    private String zipCode;
    private String deliveryMemo;
    private boolean isDefault;
    private String receiverName;
    private String receiverPhone;
}
