package com.mypetlog.mypetlogapi.repository.insuranceRepository;

import com.mypetlog.entity.insurance.RecommendationRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RecommendationRuleAPIRepository extends JpaRepository<RecommendationRule, Long> {
    /** Newest active rows first, so the active version is chosen deterministically when several rows are flagged. */
    @Query("select r from RecommendationRule r where r.active = true and r.deletedAt is null order by r.id desc")
    List<RecommendationRule> findActiveNewestFirst();

    List<RecommendationRule> findByRuleVersionAndDeletedAtIsNull(String ruleVersion);
}
