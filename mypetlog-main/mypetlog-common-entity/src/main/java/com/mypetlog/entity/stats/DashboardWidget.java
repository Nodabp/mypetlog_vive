package com.mypetlog.entity.stats;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "dashboard_widgets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardWidget extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private Users owner; // 관리자 계정

    @Column(length = 100, nullable = false)
    private String widgetType; // "KPI_CARD","CHART_BAR","LIST_TOP_VENDOR"

    @Column(length = 400)
    private String configJson; // 위치/사이즈/쿼리 파라미터

    @Column(nullable = false)
    private Integer sortOrder;
}
