package com.mypetlog.mypetlogapi.member.dto;

import lombok.*;
import jakarta.validation.constraints.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserAddressRequest {
    @NotBlank @Size(max=100) private String city;
    @NotBlank @Size(max=100) private String state;
    @NotBlank @Size(max=200) private String street;
    @NotBlank @Pattern(regexp="\\d{5}") private String zipCode;
    @NotBlank @Size(max=100) private String country;
    @NotBlank @Size(max=120) private String receiverName;
    @NotBlank @Pattern(regexp="01[016789]-\\d{3,4}-\\d{4}") private String receiverPhone;
    @Size(max=100) private String deliveryMemo;
    private Boolean isDefault;
}
