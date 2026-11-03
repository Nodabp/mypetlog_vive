package com.mypetlog.mypetlogapi.member.dto;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;

@Getter @Setter
public class UserUpdateRequest {
    @NotNull @Positive
    private Long userId;
    @NotBlank @Size(max = 60)
    private String nickname;
    @Email @Size(max = 120)
    private String email;
    @Size(max = 10)
    private String gender;
    private String birthDate;
    private String profileImageUrl;
    private String currentPassword;
    private String newPassword;

    @Size(max = 100) private String city;
    @Size(max = 100) private String country;
    @Size(max = 100) private String state;
    @Size(max = 200) private String street;
    @Size(max = 20) private String zipCode;
    @Size(max = 100) private String deliveryMemo;
    private boolean isDefault;
    @Size(max = 120) private String receiverName;
    @Pattern(regexp = "01[016789]-\\d{3,4}-\\d{4}") private String receiverPhone;
}
