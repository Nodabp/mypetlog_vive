package com.mypetlog.mypetlogapi.insurance.engine;

import com.mypetlog.entity.insurance.CoverageImportance;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Typed read access to one rule version's values (rows of recommendation_rules). */
public final class RuleSet {
    private final String version;
    private final Map<String, String> values;

    private RuleSet(String version, Map<String, String> values) {
        this.version = version;
        this.values = Map.copyOf(values);
    }

    public static RuleSet of(String version, Map<String, String> values) {
        return new RuleSet(version, values);
    }

    public String version() { return version; }

    public String text(String key) {
        String value = values.get(key);
        if (value == null) throw new IllegalStateException("Recommendation rule '" + key + "' is missing in version " + version);
        return value.trim();
    }

    public int integer(String key) {
        try {
            return Integer.parseInt(text(key));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Recommendation rule '" + key + "' is not an integer in version " + version);
        }
    }

    public List<String> codes(String key) {
        String value = text(key);
        if (value.isEmpty()) return List.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public CoverageImportance importance(String key) {
        try {
            return CoverageImportance.valueOf(text(key));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Recommendation rule '" + key + "' is not an importance in version " + version);
        }
    }
}
