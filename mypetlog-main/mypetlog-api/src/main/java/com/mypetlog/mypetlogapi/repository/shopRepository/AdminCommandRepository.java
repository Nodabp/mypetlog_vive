package com.mypetlog.mypetlogapi.repository.shopRepository;

import com.mypetlog.entity.shop.AdminCommand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AdminCommandRepository extends JpaRepository<AdminCommand, Long> {
    /**
     * Claim candidates: queued rows that are due, or running rows whose lease ended (crashed processor).
     * SKIP LOCKED lets several API servers (or threads) pick disjoint rows.
     */
    @Query(value = "select * from admin_commands where deleted_at is null and "
            + "((status = 'QUEUED' and (lease_until is null or lease_until <= :now)) or (status = 'RUNNING' and lease_until < :now)) "
            + "order by id limit :batch for update skip locked", nativeQuery = true)
    List<AdminCommand> lockDue(@Param("now") LocalDateTime now, @Param("batch") int batch);
}
