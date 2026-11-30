package com.mypetlog.mypetlogadmin.global.audit;

import com.mypetlog.entity.shop.mapped.AdminActionLog;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.repository.shopRepository.AdminActionLogRepository;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin change log (design section 6.4). Records join the caller's transaction, so a failed log write
 * rolls back the change itself. Descriptions must not contain personal data such as recipient contacts.
 */
@Service
@RequiredArgsConstructor
public class AdminAuditService {
    public static final int PAGE_SIZE = 30;
    private final AdminActionLogRepository logs;
    private final UserAdminRepository users;

    public record Row(Long id, LocalDateTime at, String admin, String action, String target, Long targetId, String description) {}

    /** Resolves the signed-in administrator (form-login username is the e-mail). */
    @Transactional(readOnly = true)
    public Users actor(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "관리자 계정을 확인할 수 없습니다."));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Users admin, AdminActionLog.ActionType type, String table, Long targetId, String description) {
        logs.save(AdminActionLog.builder().performedBy(admin).actionType(type).targetTable(table).targetId(targetId)
                .description(description.length() > 1000 ? description.substring(0, 1000) : description).build());
    }

    @Transactional(readOnly = true)
    public Page<Row> list(int page) {
        return logs.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 0), PAGE_SIZE)).map(AdminAuditService::row);
    }

    @Transactional(readOnly = true)
    public List<Row> forTarget(String table, Long id) {
        return logs.findTop20ByTargetTableAndTargetIdOrderByIdDesc(table, id).stream().map(AdminAuditService::row).toList();
    }

    private static Row row(AdminActionLog log) {
        var admin = log.getPerformedBy();
        return new Row(log.getId(), log.getCreatedAt(), admin == null ? "-" : admin.getNickname(), log.getActionType().name(),
                log.getTargetTable(), log.getTargetId(), log.getDescription());
    }
}
