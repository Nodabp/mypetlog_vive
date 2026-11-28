package com.mypetlog.entity.insurance;

/** How much a coverage item matters for a pet, as decided by the rule engine. */
public enum CoverageImportance {
    HIGH, MEDIUM, LOW;

    /** Higher rank means more important; used to merge needs from several rules deterministically. */
    public int rank() { return this == HIGH ? 3 : this == MEDIUM ? 2 : 1; }
}
