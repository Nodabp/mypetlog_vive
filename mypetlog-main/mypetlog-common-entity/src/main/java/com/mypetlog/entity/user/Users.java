package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
public class Users extends BaseEntity {

    @Column(length = 120, nullable = false)
    private String email;

    @Column(length = 200, nullable = true)
    private String passwordHash; // 소셜로그인-only 사용자는 null

    @Column(length = 60, nullable = false)
    private String nickname;

    @Column(length = 255, nullable = true)
    private String profileImageUrl;

    @Column(nullable = true)
    private LocalDate birthDate;

    @Column(length = 10)
    private String gender; // "MALE","FEMALE","UNKNOWN" 등

    @Column(nullable = false)
    private Boolean enabled;

    @Column(nullable = false)
    private Boolean locked;
}

