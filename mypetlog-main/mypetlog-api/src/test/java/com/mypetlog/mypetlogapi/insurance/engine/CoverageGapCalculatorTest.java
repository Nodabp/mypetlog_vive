package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator.GapItem;
import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator.PolicyView;
import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator.Status;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class CoverageGapCalculatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private static final List<String> NEEDED = List.of("PATELLA", "DENTAL", "SURGERY");

    private static PolicyView policy(LocalDate waitingEndsOn, String... codes) {
        return new PolicyView(waitingEndsOn, Set.of(codes));
    }

    @Test
    void withoutPoliciesEveryNeededItemIsUncovered() {
        assertThat(CoverageGapCalculator.calculate(NEEDED, List.of(), TODAY)).extracting(GapItem::status)
                .containsOnly(Status.UNCOVERED);
    }

    @Test
    void onePolicyCoversOnlyItsItemsAndTheOthersStayInTheGap() {
        List<GapItem> gap = CoverageGapCalculator.calculate(NEEDED,
                List.of(policy(TODAY.minusDays(60), "PATELLA", "ACCIDENT")), TODAY);

        assertThat(gap).extracting(GapItem::code, GapItem::status)
                .containsExactly(tuple("PATELLA", Status.COVERED), tuple("DENTAL", Status.UNCOVERED),
                        tuple("SURGERY", Status.UNCOVERED));
        assertThat(gap.getFirst().waitingUnknown()).isFalse();
    }

    @Test
    void itemInsideTheWaitingPeriodIsWaitingWithItsEndDateAndTheEndDayCountsAsInEffect() {
        List<GapItem> inside = CoverageGapCalculator.calculate(List.of("PATELLA"),
                List.of(policy(TODAY.plusDays(10), "PATELLA")), TODAY);
        assertThat(inside.getFirst().status()).isEqualTo(Status.WAITING);
        assertThat(inside.getFirst().waitingEndsOn()).isEqualTo(TODAY.plusDays(10));

        List<GapItem> endsToday = CoverageGapCalculator.calculate(List.of("PATELLA"), List.of(policy(TODAY, "PATELLA")), TODAY);
        assertThat(endsToday.getFirst().status()).isEqualTo(Status.COVERED);
    }

    @Test
    void freeFormPolicyIsCoveredButItsWaitingPeriodIsMarkedUnknown() {
        List<GapItem> gap = CoverageGapCalculator.calculate(List.of("DENTAL"), List.of(policy(null, "DENTAL")), TODAY);
        assertThat(gap.getFirst().status()).isEqualTo(Status.COVERED);
        assertThat(gap.getFirst().waitingUnknown()).isTrue();
    }

    @Test
    void aPolicyAlreadyInEffectWinsOverOneStillWaitingOrUnknown() {
        List<GapItem> gap = CoverageGapCalculator.calculate(List.of("DENTAL"), List.of(
                policy(TODAY.plusDays(20), "DENTAL"), policy(null, "DENTAL"), policy(TODAY.minusDays(1), "DENTAL")), TODAY);
        assertThat(gap.getFirst().status()).isEqualTo(Status.COVERED);
        assertThat(gap.getFirst().waitingUnknown()).isFalse();
    }

    @Test
    void earliestEndAmongWaitingPoliciesIsReported() {
        List<GapItem> gap = CoverageGapCalculator.calculate(List.of("DENTAL"),
                List.of(policy(TODAY.plusDays(20), "DENTAL"), policy(TODAY.plusDays(5), "DENTAL")), TODAY);
        assertThat(gap.getFirst().status()).isEqualTo(Status.WAITING);
        assertThat(gap.getFirst().waitingEndsOn()).isEqualTo(TODAY.plusDays(5));
    }
}
