package com.mypetlog.mypetlogadmin.insurance.dto;

import com.mypetlog.entity.insurance.ClaimStatus;
import com.mypetlog.entity.insurance.ReviewAgeBand;
import com.mypetlog.entity.insurance.ReviewVisibility;

import java.time.LocalDateTime;

public record InsuranceReviewAdminRow(
        Long id,
        Long productId,
        String productName,
        String authorNickname,
        String breedName,
        ReviewAgeBand ageBand,
        int rating,
        ClaimStatus claimStatus,
        String claimCoverageName,
        String content,
        ReviewVisibility visibility,
        LocalDateTime createdAt) {}
