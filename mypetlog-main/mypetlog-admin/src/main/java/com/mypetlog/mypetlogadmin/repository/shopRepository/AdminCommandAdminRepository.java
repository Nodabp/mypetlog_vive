package com.mypetlog.mypetlogadmin.repository.shopRepository;

import com.mypetlog.entity.shop.AdminCommand;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdminCommandAdminRepository extends JpaRepository<AdminCommand, Long> {
    Optional<AdminCommand> findByTypeAndTargetIdAndRequestKey(AdminCommand.Type type, Long targetId, String requestKey);

    boolean existsByTypeAndTargetIdAndStatusIn(AdminCommand.Type type, Long targetId, Collection<AdminCommand.Status> statuses);

    @EntityGraph(attributePaths = "requestedBy")
    Page<AdminCommand> findAllByOrderByIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "requestedBy")
    List<AdminCommand> findTop10ByTargetIdAndTypeInOrderByIdDesc(Long targetId, Collection<AdminCommand.Type> types);
}
