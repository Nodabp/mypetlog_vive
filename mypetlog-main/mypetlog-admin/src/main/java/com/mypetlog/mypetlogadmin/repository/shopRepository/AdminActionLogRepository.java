package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.mapped.AdminActionLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminActionLogRepository extends JpaRepository<AdminActionLog, Long> {
    @EntityGraph(attributePaths = "performedBy")
    Page<AdminActionLog> findAllByOrderByIdDesc(Pageable pageable);

    List<AdminActionLog> findTop20ByTargetTableAndTargetIdOrderByIdDesc(String targetTable, Long targetId);
}
