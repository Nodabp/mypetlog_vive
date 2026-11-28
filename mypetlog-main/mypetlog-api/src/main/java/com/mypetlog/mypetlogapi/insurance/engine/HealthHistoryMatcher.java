package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.HealthRecordInput;
import com.mypetlog.mypetlogapi.insurance.engine.EngineModels.HistoryTag;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns free-text health records into coverage tags with the keyword dictionary of the rule set
 * (HISTORY.CODES, HISTORY.KEYWORDS.&lt;code&gt;). Runs only on our server; the output holds a coverage code and the
 * latest matching visit date, never the record text.
 */
public final class HealthHistoryMatcher {

    /** Months of history that are looked at; the service uses it to limit the records it reads. */
    public static int lookbackMonths(RuleSet rules) {
        return rules.integer("HISTORY.LOOKBACK_MONTHS");
    }

    public List<HistoryTag> derive(List<HealthRecordInput> records, RuleSet rules, LocalDate today) {
        LocalDate since = today.minusMonths(lookbackMonths(rules));
        Map<String, LocalDate> latest = new TreeMap<>();
        for (String code : rules.codes("HISTORY.CODES")) {
            List<String> keywords = rules.codes("HISTORY.KEYWORDS." + code);
            for (HealthRecordInput r : records) {
                if (r.visitDate() == null || r.visitDate().isBefore(since) || r.visitDate().isAfter(today)) continue;
                if (r.text() == null || keywords.stream().noneMatch(r.text()::contains)) continue;
                latest.merge(code, r.visitDate(), (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        return latest.entrySet().stream().map(e -> new HistoryTag(e.getKey(), e.getValue())).toList();
    }
}
