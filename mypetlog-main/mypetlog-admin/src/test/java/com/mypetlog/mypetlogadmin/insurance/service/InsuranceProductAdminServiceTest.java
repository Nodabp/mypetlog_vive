package com.mypetlog.mypetlogadmin.insurance.service;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductForm;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.CoverageItemAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceCoverageAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceProductAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceTermsAdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InsuranceProductAdminServiceTest {
    static final LocalDate TODAY = LocalDate.of(2026, 11, 28);

    InsuranceProductAdminRepository products = mock(InsuranceProductAdminRepository.class);
    InsuranceTermsAdminRepository terms = mock(InsuranceTermsAdminRepository.class);
    InsuranceCoverageAdminRepository coverages = mock(InsuranceCoverageAdminRepository.class);
    CoverageItemAdminRepository catalog = mock(CoverageItemAdminRepository.class);
    InsuranceProductAdminService service = new InsuranceProductAdminService(products, terms, coverages, catalog);
    CoverageItem patella = item(1L, "PATELLA", "슬개골");
    CoverageItem skin = item(2L, "SKIN", "피부");

    @BeforeEach
    void setUp() {
        service.useClock(Clock.fixed(Instant.parse("2026-11-28T00:00:00Z"), ZoneId.of("UTC")));
        when(catalog.findByDeletedAtIsNullOrderByIdAsc()).thenReturn(List.of(patella, skin));
        when(coverages.findByProductIdOrderByCoverageItemIdAsc(any())).thenReturn(List.of());
        when(products.save(any())).thenAnswer(a -> {
            InsuranceProduct p = a.getArgument(0);
            p.setId(10L);
            return p;
        });
    }

    static CoverageItem item(Long id, String code, String name) {
        var i = CoverageItem.builder().code(code).name(name).build();
        i.setId(id);
        return i;
    }

    InsuranceProductForm valid() {
        var f = new InsuranceProductForm();
        f.setName("가상 펫보험 플랜");
        f.setProviderName("가상손해보험");
        f.setTargetSpecies(TargetSpecies.DOG);
        f.setMinJoinAgeMonths(2);
        f.setMaxJoinAgeMonths(96);
        f.setMonthlyPremiumFrom(new BigDecimal("25000"));
        f.setPremiumBasis("3세 소형견 기준");
        f.setCoverageRatePercent(70);
        f.setSourceUrl("https://example.invalid/disclosure.pdf");
        f.setSourceCheckedAt(TODAY.minusDays(3));
        f.setCoverages(lines(true, false));
        return f;
    }

    List<InsuranceProductForm.CoverageLine> lines(boolean selectPatella, boolean selectSkin) {
        var out = new ArrayList<InsuranceProductForm.CoverageLine>();
        for (var pair : new Object[][]{{1L, selectPatella}, {2L, selectSkin}}) {
            var l = new InsuranceProductForm.CoverageLine();
            l.setCoverageItemId((Long) pair[0]);
            l.setSelected((Boolean) pair[1]);
            out.add(l);
        }
        return out;
    }

    List<String> fields(InsuranceProductForm f) {
        try {
            service.create(f);
            return List.of();
        } catch (InsuranceValidationException e) {
            return e.issues().stream().map(InsuranceValidationException.Issue::field).toList();
        }
    }

    InsuranceProductTerms stored(ReviewStatus status) {
        var p = InsuranceProduct.builder().name("가상 펫보험 플랜").providerName("가상손해보험").active(true).build();
        p.setId(10L);
        var t = InsuranceProductTerms.builder().product(p).targetSpecies(TargetSpecies.DOG)
                .monthlyPremiumFrom(Money.builder().amount(new BigDecimal("25000")).currency("KRW").build())
                .premiumBasis("3세 소형견 기준").sourceUrl("https://example.invalid/d.pdf")
                .sourceCheckedAt(TODAY.minusDays(1)).reviewStatus(status).build();
        when(terms.findByProductIdAndDeletedAtIsNullAndProductDeletedAtIsNull(10L)).thenReturn(Optional.of(t));
        return t;
    }

    InsuranceProductCoverage link() {
        return InsuranceProductCoverage.builder().coverageItem(patella).build();
    }

    // ---- 등록 ----

    @Test
    void createSavesProductAndTermsAsDraftWithKrwMoney() {
        var result = service.create(valid());
        assertEquals(10L, result.id());
        var terms1 = ArgumentCaptor.forClass(InsuranceProductTerms.class);
        verify(terms).save(terms1.capture());
        assertEquals(ReviewStatus.DRAFT, terms1.getValue().getReviewStatus());
        assertEquals("KRW", terms1.getValue().getMonthlyPremiumFrom().getCurrency());
        assertNull(terms1.getValue().getExtractionModelVersion());
        var saved = ArgumentCaptor.forClass(InsuranceProductCoverage.class);
        verify(coverages).save(saved.capture());
        assertEquals("PATELLA", saved.getValue().getCoverageItem().getCode());
    }

    @Test
    void requiredFieldsAreEnforced() {
        var f = new InsuranceProductForm();
        f.setCoverages(lines(false, false));
        var bad = fields(f);
        assertTrue(bad.containsAll(List.of("name", "providerName", "targetSpecies", "sourceUrl", "sourceCheckedAt")), bad.toString());
        verifyNoInteractions(terms);
    }

    @Test
    void sourceUrlMustBeHttpOrHttps() {
        for (String url : new String[]{"ftp://example.invalid/a", "javascript:alert(1)", "not a url", "https:///nohost"}) {
            var f = valid();
            f.setSourceUrl(url);
            assertEquals(List.of("sourceUrl"), fields(f), url);
        }
    }

    @Test
    void rangesAndAmountsAreChecked() {
        var f = valid();
        f.setMinJoinAgeMonths(50);
        f.setMaxJoinAgeMonths(10);
        f.setCoverageRatePercent(101);
        f.setWaitingPeriodDays(-1);
        f.setRenewalLimitAgeYears(80);
        f.setMonthlyPremiumFrom(new BigDecimal("-1"));
        f.setDeductible(new BigDecimal("-5"));
        var bad = fields(f);
        assertTrue(bad.containsAll(List.of("maxJoinAgeMonths", "coverageRatePercent", "waitingPeriodDays",
                "renewalLimitAgeYears", "monthlyPremiumFrom", "deductible")), bad.toString());
    }

    @Test
    void premiumNeedsBasisAndCheckedDateCannotBeFuture() {
        var f = valid();
        f.setPremiumBasis(" ");
        f.setSourceCheckedAt(TODAY.plusDays(1));
        assertEquals(List.of("premiumBasis", "sourceCheckedAt"), fields(f));
    }

    @Test
    void coverageLimitMustBeNonNegativeAndUnknownItemsAreRejected() {
        var f = valid();
        f.getCoverages().get(0).setLimitAmount(new BigDecimal("-1"));
        assertEquals(List.of("coverages[0].limitAmount"), fields(f));

        var g = valid();
        var ghost = new InsuranceProductForm.CoverageLine();
        ghost.setCoverageItemId(999L);
        ghost.setSelected(true);
        g.getCoverages().add(ghost);
        assertEquals(List.of("coverages"), fields(g));
    }

    @Test
    void draftMayBeSavedWithoutCoverage() {
        var f = valid();
        f.setCoverages(lines(false, false));
        assertDoesNotThrow(() -> service.create(f));
    }

    @Test
    void bannedExpressionsOnlyWarn() {
        var f = valid();
        f.setName("업계 최고 보장 플랜");
        f.getCoverages().get(0).setNote("무조건 보장");
        var result = service.create(f);
        assertEquals(2, result.warnings().size());
        assertTrue(result.warnings().get(0).contains("BAN-07"));
    }

    // ---- 수정 ----

    @Test
    void archivedProductCannotBeEdited() {
        stored(ReviewStatus.ARCHIVED);
        assertThrows(InsuranceStateException.class, () -> service.update(10L, valid()));
    }

    @Test
    void publishedProductKeepsCoverageRequirementOnEdit() {
        stored(ReviewStatus.PUBLISHED);
        var f = valid();
        f.setCoverages(lines(false, false));
        var e = assertThrows(InsuranceValidationException.class, () -> service.update(10L, f));
        assertEquals("coverages", e.issues().get(0).field());
        verify(coverages, never()).save(any());
    }

    @Test
    void updateRemovesUnselectedCoverageRows() {
        var t = stored(ReviewStatus.DRAFT);
        var old = InsuranceProductCoverage.builder().coverageItem(skin).product(t.getProduct()).build();
        when(coverages.findByProductIdOrderByCoverageItemIdAsc(10L)).thenReturn(List.of(old));
        service.update(10L, valid());
        verify(coverages).deleteAll(List.of(old));
        assertEquals(ReviewStatus.DRAFT, t.getReviewStatus());
    }

    @Test
    void missingProductIsNotFound() {
        when(terms.findByProductIdAndDeletedAtIsNullAndProductDeletedAtIsNull(77L)).thenReturn(Optional.empty());
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.approve(77L));
    }

    // ---- 상태 전이 ----

    @Test
    void approveRequiresAtLeastOneCoverage() {
        var t = stored(ReviewStatus.DRAFT);
        var e = assertThrows(InsuranceValidationException.class, () -> service.approve(10L));
        assertEquals("coverages", e.issues().get(0).field());
        assertEquals(ReviewStatus.DRAFT, t.getReviewStatus());
    }

    @Test
    void approveRechecksRequiredFields() {
        var t = stored(ReviewStatus.DRAFT);
        t.setSourceUrl("ftp://bad");
        when(coverages.findByProductIdOrderByCoverageItemIdAsc(10L)).thenReturn(List.of(link()));
        assertThrows(InsuranceValidationException.class, () -> service.approve(10L));
        assertEquals(ReviewStatus.DRAFT, t.getReviewStatus());
    }

    @Test
    void approveMovesDraftToPublished() {
        var t = stored(ReviewStatus.DRAFT);
        when(coverages.findByProductIdOrderByCoverageItemIdAsc(10L)).thenReturn(List.of(link()));
        service.approve(10L);
        assertEquals(ReviewStatus.PUBLISHED, t.getReviewStatus());
    }

    @Test
    void onlyDraftCanBeApprovedAndOnlyPublishedCanBeArchived() {
        stored(ReviewStatus.PUBLISHED);
        assertThrows(InsuranceStateException.class, () -> service.approve(10L));
        stored(ReviewStatus.DRAFT);
        assertThrows(InsuranceStateException.class, () -> service.archive(10L));
        stored(ReviewStatus.ARCHIVED);
        assertThrows(InsuranceStateException.class, () -> service.approve(10L));
        assertThrows(InsuranceStateException.class, () -> service.archive(10L));
    }

    @Test
    void archiveMovesPublishedToArchived() {
        var t = stored(ReviewStatus.PUBLISHED);
        service.archive(10L);
        assertEquals(ReviewStatus.ARCHIVED, t.getReviewStatus());
    }

    // ---- 조회 ----

    @Test
    void detailFlagsStaleAfter180DaysAndCustomerVisibility() {
        var t = stored(ReviewStatus.PUBLISHED);
        t.setSourceCheckedAt(TODAY.minusDays(181));
        var d = service.detail(10L);
        assertTrue(d.stale());
        assertTrue(d.visibleToCustomers());
        t.setSourceCheckedAt(TODAY.minusDays(180));
        t.getProduct().setActive(false);
        d = service.detail(10L);
        assertFalse(d.stale());
        assertFalse(d.visibleToCustomers());
    }
}
