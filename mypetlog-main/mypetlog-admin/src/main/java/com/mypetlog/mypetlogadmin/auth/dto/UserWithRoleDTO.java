package com.mypetlog.mypetlogadmin.auth.dto;

import com.mypetlog.entity.user.Users;

public record UserWithRoleDTO(
        // 레코드 클래스는 생성자가 포함됨.
        Users user,
        String roleCode,
        String roleName
){}

