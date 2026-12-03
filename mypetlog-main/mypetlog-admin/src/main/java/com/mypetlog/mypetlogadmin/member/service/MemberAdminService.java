package com.mypetlog.mypetlogadmin.member.service;

import com.mypetlog.entity.shop.mapped.AdminActionLog;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.member.dto.MemberViews;
import com.mypetlog.mypetlogadmin.member.dto.MemberViews.Action;
import com.mypetlog.mypetlogadmin.member.dto.MemberViews.State;
import com.mypetlog.mypetlogadmin.repository.userRepository.AuthTokenAdminRepository;
import com.mypetlog.mypetlogadmin.repository.userRepository.UserAdminRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Member account management: search, detail and account status (lock / disable).
 * Locking or disabling also revokes the member's API tokens, because the API checks the account flags only at
 * password login; revoked tokens are rejected by the JWT filter, refresh and the chat handshake.
 * Administrator accounts are not changed here, so nobody can lock out the operators from this screen.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MemberAdminService {
    public static final int PAGE_SIZE = 20;
    static final String TABLE = "users";
    private static final int REASON_MAX = 200;

    private final UserAdminRepository users;
    private final AuthTokenAdminRepository tokens;
    private final AdminAuditService audit;
    private final EntityManager em;

    public record Filter(String keyword, State state) {
        public String trimmedKeyword() {return keyword == null ? "" : keyword.trim();}
    }

    @Transactional(readOnly = true)
    public Page<MemberViews.Row> list(Filter filter, int page) {
        Specification<Users> spec = (root, q, cb) -> cb.isNull(root.get("deletedAt"));
        String keyword = filter.trimmedKeyword();
        if (!keyword.isEmpty()) {
            String like = "%" + keyword.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("email")), like, '\\'),
                    cb.like(cb.lower(root.get("nickname")), like, '\\')));
        }
        if (filter.state() != null) {
            spec = spec.and(switch (filter.state()) {
                case DISABLED -> (root, q, cb) -> cb.isFalse(root.get("enabled"));
                case LOCKED -> (root, q, cb) -> cb.and(cb.isTrue(root.get("enabled")), cb.isTrue(root.get("locked")));
                case ACTIVE -> (root, q, cb) -> cb.and(cb.isTrue(root.get("enabled")), cb.isFalse(root.get("locked")));
            });
        }
        var result = users.findAll(spec, PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Order.desc("id"))));
        var roles = roleCodes(result.getContent().stream().map(Users::getId).toList());
        return result.map(u -> new MemberViews.Row(u.getId(), u.getEmail(), u.getNickname(), roles.getOrDefault(u.getId(), List.of()),
                Boolean.TRUE.equals(u.getEnabled()), Boolean.TRUE.equals(u.getLocked()), StringUtils.hasText(u.getPasswordHash()),
                u.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public MemberViews.Detail detail(Long id, String adminEmail) {
        var user = users.findById(id).filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));
        var roles = roleCodes(List.of(id)).getOrDefault(id, List.of());
        var providers = em.createQuery("select distinct o.provider from OauthAccount o where o.users.id = :id and o.deletedAt is null order by o.provider", String.class)
                .setParameter("id", id).getResultList();
        var activity = new MemberViews.Activity(
                count("select count(p) from Pet p where p.owner.id = :id and p.deletedAt is null", id),
                count("select count(b) from Board b where b.author.id = :id and b.deletedAt is null", id),
                count("select count(c) from BoardComment c where c.author.id = :id and c.deletedAt is null", id),
                count("select count(o) from ShopOrder o where o.users.id = :id and o.deletedAt is null", id),
                count("select count(m) from MarketProduct m where m.seller.id = :id and m.deletedAt is null", id),
                count("select count(t) from MarketTransaction t where t.buyer.id = :id and t.deletedAt is null", id));
        String protectedReason = protectedReason(user, roles, adminEmail);
        return new MemberViews.Detail(user.getId(), user.getEmail(), user.getNickname(), user.getGender(), user.getBirthDate(),
                user.getCreatedAt(), Boolean.TRUE.equals(user.getEnabled()), Boolean.TRUE.equals(user.getLocked()),
                StringUtils.hasText(user.getPasswordHash()), roles, providers, tokens.countActive(id), activity,
                protectedReason != null, protectedReason);
    }

    /**
     * Applies one status action. {@code expected} is the state the administrator saw; a different current state means
     * someone else changed the account in the meantime, and the request is refused instead of silently re-applied.
     *
     * @return number of API tokens revoked (0 for UNLOCK / ENABLE)
     */
    public int change(Long id, Action action, State expected, String reason, Users admin) {
        if (action == null || expected == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 값을 확인해 주세요.");
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty() || why.length() > REASON_MAX)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "사유를 1~" + REASON_MAX + "자로 입력해 주세요.");
        var user = users.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."));
        var current = state(user);
        if (current != expected)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "회원 상태가 바뀌었습니다. 현재 상태: " + current.getLabel() + ". 화면을 새로 고쳐 주세요.");
        String blocked = protectedReason(user, roleCodes(List.of(id)).getOrDefault(id, List.of()), admin.getEmail());
        if (blocked != null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, blocked);

        boolean enabled = Boolean.TRUE.equals(user.getEnabled());
        boolean locked = Boolean.TRUE.equals(user.getLocked());
        switch (action) {
            case LOCK -> {
                if (!enabled || locked) throw invalid(action, current);
                user.setLocked(true);
            }
            case UNLOCK -> {
                if (!enabled || !locked) throw invalid(action, current);
                user.setLocked(false);
            }
            case DISABLE -> {
                if (!enabled) throw invalid(action, current);
                user.setEnabled(false);
            }
            case ENABLE -> {
                if (enabled) throw invalid(action, current);
                user.setEnabled(true);
            }
        }
        int revoked = (action == Action.LOCK || action == Action.DISABLE) ? tokens.revokeAll(id) : 0;
        var after = state(user);
        audit.record(admin, AdminActionLog.ActionType.UPDATE, TABLE, id,
                "회원 상태: " + current.getLabel() + " -> " + after.getLabel() + " (" + action.getLabel() + ")"
                        + (revoked > 0 ? ", API 토큰 " + revoked + "개 폐기" : "") + ", 사유: " + why);
        return revoked;
    }

    private static ResponseStatusException invalid(Action action, State current) {
        return new ResponseStatusException(HttpStatus.CONFLICT, current.getLabel() + " 상태에서는 " + action.getLabel() + "할 수 없습니다.");
    }

    private static State state(Users user) {
        if (!Boolean.TRUE.equals(user.getEnabled())) return State.DISABLED;
        return Boolean.TRUE.equals(user.getLocked()) ? State.LOCKED : State.ACTIVE;
    }

    private static String protectedReason(Users user, List<String> roles, String adminEmail) {
        if (user.getEmail() != null && user.getEmail().equalsIgnoreCase(adminEmail)) return "본인 계정의 상태는 바꿀 수 없습니다.";
        if (roles.contains("ADMIN")) return "관리자 계정의 상태는 이 화면에서 바꿀 수 없습니다.";
        return null;
    }

    private long count(String jpql, Long id) {
        return em.createQuery(jpql, Long.class).setParameter("id", id).getSingleResult();
    }

    private Map<Long, List<String>> roleCodes(List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return users.findRoleCodes(ids).stream().collect(Collectors.groupingBy(r -> (Long) r[0], LinkedHashMap::new,
                Collectors.mapping(r -> (String) r[1], Collectors.toList())));
    }
}
