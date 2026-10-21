package com.mypetlog.entity.shop.mapped;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "admin_action_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminActionLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by", nullable = false)
    private Users performedBy; // 관리자 User

    @Enumerated(EnumType.STRING)
    @Column(length = 50, nullable = false)
    private ActionType actionType; // CREATE, UPDATE, DELETE

    @Column(name = "target_table", nullable = false, length = 100)
    private String targetTable;

    @Column(nullable = false)
    private Long targetId;

    @Lob
    private String description;

    public enum ActionType {
        CREATE, UPDATE, DELETE
    }
}

