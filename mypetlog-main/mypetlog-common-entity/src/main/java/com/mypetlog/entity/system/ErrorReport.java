package com.mypetlog.entity.system;

import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "error_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorReport extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id")
    private Users reporter; // 이름주의 할것.

    @Column(length = 100, nullable = false)
    private String source; // "API","ADMIN","WS","NODE_CHAT"

    @Column(length = 200, nullable = false)
    private String title;

    @Column(length = 4000, nullable = false)
    private String detail;

    @Column(length = 255)
    private String relatedUrl;

    @Column(length = 255)
    private String stackHash; // 동일 오류 그룹핑용
}
