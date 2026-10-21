package com.mypetlog.mypetlogapi.member.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserDeleteRequest {
    private Long userId;
    private String currentPassword;
}
