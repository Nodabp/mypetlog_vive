package com.mypetlog.mypetlogadmin.insurance.service;

import com.mypetlog.entity.insurance.ClaimStatus;
import com.mypetlog.entity.insurance.InsuranceReview;
import com.mypetlog.entity.insurance.ReviewAgeBand;
import com.mypetlog.entity.insurance.ReviewVisibility;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceReviewAdminRow;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceReviewAdminRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class InsuranceReviewAdminService {
    static final int PAGE_SIZE = 20;

    private final InsuranceReviewAdminRepository reviews;

    public Page<InsuranceReviewAdminRow> list(ReviewVisibility visibility, int page) {
        var pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        var result = visibility == null
                ? reviews.findByDeletedAtIsNull(pageable)
                : reviews.findByDeletedAtIsNullAndVisibility(visibility, pageable);
        return result.map(InsuranceReviewAdminService::toRow);
    }

    public ReviewVisibility toggleVisibility(Long reviewId) {
        InsuranceReview review = reviews.findByIdAndDeletedAtIsNull(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "후기를 찾을 수 없습니다."));
        ReviewVisibility next = review.getVisibility() == ReviewVisibility.VISIBLE
                ? ReviewVisibility.HIDDEN
                : ReviewVisibility.VISIBLE;
        review.setVisibility(next);
        reviews.save(review);
        return next;
    }

    private static InsuranceReviewAdminRow toRow(InsuranceReview r) {
        String author = r.getAuthor() == null || r.getAuthor().getNickname() == null || r.getAuthor().getNickname().isBlank()
                ? "-" : r.getAuthor().getNickname();
        return new InsuranceReviewAdminRow(
                r.getId(),
                r.getProduct().getId(),
                r.getProduct().getName(),
                author,
                r.getBreed() == null ? null : r.getBreed().getName(),
                r.getAgeBand() == null ? ReviewAgeBand.UNKNOWN : r.getAgeBand(),
                r.getRating(),
                r.getClaimStatus() == null ? ClaimStatus.NONE : r.getClaimStatus(),
                r.getClaimCoverageItem() == null ? null : r.getClaimCoverageItem().getName(),
                r.getContent(),
                r.getVisibility() == null ? ReviewVisibility.VISIBLE : r.getVisibility(),
                r.getCreatedAt());
    }
}
