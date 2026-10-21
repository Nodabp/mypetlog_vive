package com.mypetlog.entity.user;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "roles",
        uniqueConstraints = @UniqueConstraint(name = "uq_roles_code", columnNames = {"code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Role extends BaseEntity {

    @Column(length = 50, nullable = false)
    private String code;   // "ADMIN", "USER", "VENDOR_OWNER"

    @Column(length = 100, nullable = false)
    private String name;  // 한글명

    @Column(length = 255)
    private String description;

}
