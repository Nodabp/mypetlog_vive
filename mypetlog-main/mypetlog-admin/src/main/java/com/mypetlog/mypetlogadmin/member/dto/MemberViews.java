package com.mypetlog.mypetlogadmin.member.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class MemberViews {
    private MemberViews() {}

    public enum State {
        ACTIVE("정상"), LOCKED("잠금"), DISABLED("비활성");
        private final String label;
        State(String label) {this.label = label;}
        public String getLabel() {return label;}
    }

    public enum Action {
        LOCK("잠금"), UNLOCK("잠금 해제"), DISABLE("비활성"), ENABLE("활성");
        private final String label;
        Action(String label) {this.label = label;}
        public String getLabel() {return label;}
    }

    public record Row(Long id, String email, String nickname, List<String> roles, boolean enabled, boolean locked,
                      boolean passwordLogin, LocalDateTime joinedAt) {
        public State state() {return !enabled ? State.DISABLED : locked ? State.LOCKED : State.ACTIVE;}
    }

    public record Activity(long pets, long boards, long comments, long shopOrders, long marketProducts, long marketPurchases) {}

    public record Detail(Long id, String email, String nickname, String gender, java.time.LocalDate birthDate,
                         LocalDateTime joinedAt, boolean enabled, boolean locked, boolean passwordLogin,
                         List<String> roles, List<String> socialProviders, long activeTokens, Activity activity,
                         boolean protectedAccount, String protectedReason) {
        public State state() {return !enabled ? State.DISABLED : locked ? State.LOCKED : State.ACTIVE;}
        public boolean admin() {return roles.contains("ADMIN");}
    }
}
