package com.mypetlog.mypetlogapi.insurance.engine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Coverage gap = coverages the rule engine says are needed minus coverages the owner's ACTIVE policies cover.
 * Pure rules, no I/O: the caller passes only ACTIVE policies. Waiting period (design: start date + waitingPeriodDays of the
 * registered product's terms) ends on the day {@code startDate + waitingPeriodDays}; before that day the item is WAITING.
 * A free-form policy, or a registered product without a waiting period, has an unknown waiting period.
 */
public final class CoverageGapCalculator {
    private CoverageGapCalculator() {}

    public enum Status { COVERED, WAITING, UNCOVERED }

    /**
     * @param waitingEndsOn start date + waiting days, or null when the waiting period is unknown
     * @param codes         coverage item codes the policy covers
     */
    public record PolicyView(LocalDate waitingEndsOn, Set<String> codes) {}

    /** @param waitingEndsOn only for WAITING; @param waitingUnknown only for COVERED items that rest on policies with an unknown waiting period */
    public record GapItem(String code, Status status, LocalDate waitingEndsOn, boolean waitingUnknown) {}

    /** Result per needed code, in the order of {@code neededCodes}. */
    public static List<GapItem> calculate(List<String> neededCodes, List<PolicyView> activePolicies, LocalDate today) {
        List<GapItem> items = new ArrayList<>();
        for (String code : neededCodes) {
            List<PolicyView> covering = activePolicies.stream().filter(p -> p.codes().contains(code)).toList();
            if (covering.isEmpty()) {
                items.add(new GapItem(code, Status.UNCOVERED, null, false));
                continue;
            }
            boolean inEffect = covering.stream().anyMatch(p -> p.waitingEndsOn() != null && !p.waitingEndsOn().isAfter(today));
            if (inEffect) {
                items.add(new GapItem(code, Status.COVERED, null, false));
                continue;
            }
            // Not shown as waiting while any covering policy could already be in effect (unknown waiting period).
            if (covering.stream().anyMatch(p -> p.waitingEndsOn() == null)) {
                items.add(new GapItem(code, Status.COVERED, null, true));
                continue;
            }
            LocalDate earliest = covering.stream().map(PolicyView::waitingEndsOn).min(LocalDate::compareTo).orElseThrow();
            items.add(new GapItem(code, Status.WAITING, earliest, false));
        }
        return items;
    }
}
