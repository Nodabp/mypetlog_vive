package com.mypetlog.entity.insurance;

import com.mypetlog.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/**
 * One tunable value of the recommendation rules (age thresholds, score weights, ...).
 * Rows sharing a ruleVersion form one rule set; changing a value means publishing a new ruleVersion.
 */
@Entity
@Table(name = "recommendation_rules",
        uniqueConstraints = @UniqueConstraint(name = "uq_recommendation_rule", columnNames = {"rule_version", "rule_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationRule extends BaseEntity {
    @Column(nullable = false, length = 20)
    private String ruleVersion;

    @Column(nullable = false, length = 80)
    private String ruleKey;

    @Column(nullable = false, length = 200)
    private String ruleValue;

    @Column(length = 300)
    private String description;

    /** Exactly one rule version should be active; the engine uses the active one. */
    @Column(nullable = false)
    private Boolean active;
}
