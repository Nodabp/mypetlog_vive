package com.mypetlog.mypetlogadmin.insurance.service;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductDetail;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductForm;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductRow;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceValidationException.Issue;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.CoverageItemAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceCoverageAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceProductAdminRepository;
import com.mypetlog.mypetlogadmin.repository.insuranceRepository.InsuranceTermsAdminRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 펫보험 상품 등록·수정·승인. 고객 추천에는 PUBLISHED이고 active인 상품만 노출된다(api 규칙 엔진).
 * 상태 전이: DRAFT → PUBLISHED(승인), PUBLISHED → ARCHIVED. 그 외 전이는 허용하지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class InsuranceProductAdminService {
    /** api 모듈의 SOURCE.STALE_DAYS와 같은 값. 이 일수를 넘기면 고객 화면에 갱신 필요로 표시된다. */
    public static final int STALE_DAYS = 180;
    static final String CURRENCY = "KRW";
    static final int PAGE_SIZE = 20;
    private static final BigDecimal MAX_MONEY = new BigDecimal("1000000000000");

    /** 문구 가이드 3장의 금지 표현 중 상품명·산정 기준·비고에 들어갈 수 있는 대표 패턴. 저장은 막지 않고 경고만 한다. */
    private static final Map<String, Pattern> BANNED = new LinkedHashMap<>();
    static {
        banned("BAN-01", "가입\\s*(하세요|해\\s*보세요|을\\s*권장|을\\s*권유|을\\s*추천)");
        banned("BAN-02", "(지금|바로|즉시|어서|빨리)\\s*가입");
        banned("BAN-07", "(최고|최상|최강|역대급|압도적)");
        banned("BAN-08", "(가장|제일)\\s*(좋은|좋고|유리한|우수한|뛰어난|완벽한|알맞은)");
        banned("BAN-09", "(1위|넘버원|No\\.?\\s*1|베스트|BEST|TOP\\s*\\d+)");
        banned("BAN-12", "(가성비\\s*최고|가장\\s*저렴한|최저가|제일\\s*싼)");
        banned("BAN-13", "(강력|적극|꼭|반드시|단연)\\s*추천");
        banned("BAN-14", "무조건\\s*(보장|지급|보상|가능)");
        banned("BAN-15", "(100%\\s*(보장|보상|지급)|전액\\s*(보장|보상|지원))");
        banned("BAN-18", "(걱정\\s*끝|병원비\\s*걱정\\s*(없는|없이)|완벽\\s*보장)");
        banned("BAN-19", "(예외\\s*없이|제한\\s*없이|조건\\s*없이)");
        banned("BAN-29", "(단독\\s*혜택|제휴\\s*할인|특별\\s*할인|캐시백|사은품|경품)");
        banned("BAN-33", "(최근\\s*인기|인기\\s*(상품|보험)|많은\\s*보호자가\\s*선택)");
        banned("BAN-35", "(인상이?\\s*적|보험료가?\\s*오르지\\s*않|평생\\s*동일\\s*보험료)");
    }

    private static void banned(String id, String regex) {
        BANNED.put(id, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
    }

    private final InsuranceProductAdminRepository products;
    private final InsuranceTermsAdminRepository terms;
    private final InsuranceCoverageAdminRepository coverages;
    private final CoverageItemAdminRepository catalog;

    private Clock clock = Clock.systemDefaultZone();

    /** 테스트에서 오늘 날짜를 고정하는 용도. */
    void useClock(Clock clock) {
        this.clock = clock;
    }

    public record SaveResult(Long id, List<String> warnings) {
    }

    // ---------- 조회 ----------

    public Page<InsuranceProductRow> list(ReviewStatus status, int page) {
        var pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "updatedAt"));
        var result = status == null
                ? terms.findByDeletedAtIsNullAndProductDeletedAtIsNull(pageable)
                : terms.findByDeletedAtIsNullAndProductDeletedAtIsNullAndReviewStatus(status, pageable);
        return result.map(t -> {
            long days = daysSince(t.getSourceCheckedAt());
            return new InsuranceProductRow(t.getProduct().getId(), t.getProduct().getName(),
                    t.getProduct().getProviderName(), t.getReviewStatus(),
                    Boolean.TRUE.equals(t.getProduct().getActive()), t.getTargetSpecies(),
                    t.getSourceCheckedAt(), days, days > STALE_DAYS);
        });
    }

    public InsuranceProductDetail detail(Long productId) {
        var t = termsOf(productId);
        var form = toForm(t, coverages.findByProductIdOrderByCoverageItemIdAsc(productId));
        long days = daysSince(t.getSourceCheckedAt());
        var views = form.getCoverages().stream().filter(InsuranceProductForm.CoverageLine::isSelected)
                .map(l -> new InsuranceProductDetail.CoverageView(l.getCode(), l.getLabel(), l.getLimitAmount(), l.getNote()))
                .toList();
        boolean visible = t.getReviewStatus() == ReviewStatus.PUBLISHED && Boolean.TRUE.equals(t.getProduct().getActive());
        return new InsuranceProductDetail(productId, form, t.getReviewStatus(), days, days > STALE_DAYS, visible, views);
    }

    public InsuranceProductForm blankForm() {
        var form = new InsuranceProductForm();
        form.setSourceCheckedAt(LocalDate.now(clock));
        form.setCoverages(merge(List.of(), catalog.findByDeletedAtIsNullOrderByIdAsc()));
        return form;
    }

    public InsuranceProductForm formFor(Long productId) {
        return detail(productId).form();
    }

    /** 제출된 보장 줄을 카탈로그 순서·라벨로 맞춘다(재표시용). 모르는 항목은 버린다. */
    public InsuranceProductForm withCatalog(InsuranceProductForm form) {
        form.setCoverages(merge(form.getCoverages(), catalog.findByDeletedAtIsNullOrderByIdAsc()));
        return form;
    }

    // ---------- 등록·수정 ----------

    public SaveResult create(InsuranceProductForm form) {
        var items = catalog.findByDeletedAtIsNullOrderByIdAsc();
        var issues = new ArrayList<>(normalize(form, items));
        issues.addAll(validate(form, false));
        if (!issues.isEmpty()) throw new InsuranceValidationException(issues);

        var product = InsuranceProduct.builder().build();
        applyProduct(product, form);
        products.save(product);
        var t = InsuranceProductTerms.builder().product(product).reviewStatus(ReviewStatus.DRAFT).build();
        applyTerms(t, form);
        terms.save(t);
        syncCoverages(product, form, items);
        return new SaveResult(product.getId(), warnings(form));
    }

    public SaveResult update(Long productId, InsuranceProductForm form) {
        var t = termsOf(productId);
        if (t.getReviewStatus() == ReviewStatus.ARCHIVED)
            throw new InsuranceStateException("보관된 상품은 수정할 수 없습니다.");
        var items = catalog.findByDeletedAtIsNullOrderByIdAsc();
        var issues = new ArrayList<>(normalize(form, items));
        // 이미 공개된 상품은 검수를 다시 거치지 않으므로 승인과 같은 기준(보장 1개 이상)을 유지한다.
        issues.addAll(validate(form, t.getReviewStatus() == ReviewStatus.PUBLISHED));
        if (!issues.isEmpty()) throw new InsuranceValidationException(issues);

        applyProduct(t.getProduct(), form);
        applyTerms(t, form);
        syncCoverages(t.getProduct(), form, items);
        return new SaveResult(productId, warnings(form));
    }

    // ---------- 승인 흐름 ----------

    /** DRAFT → PUBLISHED. 저장된 값을 다시 검증하고 보장 연결이 1개 이상이어야 한다. */
    public void approve(Long productId) {
        var t = termsOf(productId);
        if (t.getReviewStatus() != ReviewStatus.DRAFT)
            throw new InsuranceStateException("검수 대기(DRAFT) 상품만 승인할 수 있습니다.");
        var stored = toForm(t, coverages.findByProductIdOrderByCoverageItemIdAsc(productId));
        var issues = validate(stored, true);
        if (!issues.isEmpty()) throw new InsuranceValidationException(issues);
        t.setReviewStatus(ReviewStatus.PUBLISHED);
        terms.save(t);
    }

    /** PUBLISHED → ARCHIVED. */
    public void archive(Long productId) {
        var t = termsOf(productId);
        if (t.getReviewStatus() != ReviewStatus.PUBLISHED)
            throw new InsuranceStateException("공개(PUBLISHED) 상품만 보관할 수 있습니다.");
        t.setReviewStatus(ReviewStatus.ARCHIVED);
        terms.save(t);
    }

    // ---------- 검증 ----------

    /** 보장 줄을 카탈로그 기준으로 정리하고 알 수 없는 항목·중복을 보고한다. */
    List<Issue> normalize(InsuranceProductForm form, List<CoverageItem> items) {
        var issues = new ArrayList<Issue>();
        var known = new HashSet<Long>();
        items.forEach(i -> known.add(i.getId()));
        var seen = new HashSet<Long>();
        for (var line : form.getCoverages()) {
            if (line.getCoverageItemId() == null || !known.contains(line.getCoverageItemId())) {
                if (line.isSelected()) issues.add(new Issue("coverages", "존재하지 않는 보장 항목입니다."));
            } else if (!seen.add(line.getCoverageItemId())) {
                issues.add(new Issue("coverages", "같은 보장 항목이 중복되었습니다."));
            }
        }
        form.setCoverages(merge(form.getCoverages(), items));
        return issues;
    }

    List<Issue> validate(InsuranceProductForm f, boolean requireCoverage) {
        var out = new ArrayList<Issue>();
        required(out, "name", f.getName(), 150, "상품명");
        required(out, "providerName", f.getProviderName(), 200, "보험사");
        optionalLength(out, "planCode", f.getPlanCode(), 50, "플랜 코드");
        if (f.getTargetSpecies() == null) out.add(new Issue("targetSpecies", "대상 종을 선택해 주세요."));

        range(out, "minJoinAgeMonths", f.getMinJoinAgeMonths(), 0, 600, "최소 가입 연령(개월)");
        range(out, "maxJoinAgeMonths", f.getMaxJoinAgeMonths(), 0, 600, "최대 가입 연령(개월)");
        if (f.getMinJoinAgeMonths() != null && f.getMaxJoinAgeMonths() != null
                && f.getMinJoinAgeMonths() > f.getMaxJoinAgeMonths())
            out.add(new Issue("maxJoinAgeMonths", "최대 가입 연령은 최소 가입 연령 이상이어야 합니다."));
        range(out, "renewalLimitAgeYears", f.getRenewalLimitAgeYears(), 0, 50, "갱신 한도(세)");
        range(out, "coverageRatePercent", f.getCoverageRatePercent(), 0, 100, "보장 비율(%)");
        range(out, "waitingPeriodDays", f.getWaitingPeriodDays(), 0, 3650, "대기 기간(일)");
        money(out, "monthlyPremiumFrom", f.getMonthlyPremiumFrom(), "대표 월 보험료");
        money(out, "deductible", f.getDeductible(), "자기부담금");
        optionalLength(out, "premiumBasis", f.getPremiumBasis(), 300, "보험료 산정 기준");
        if (f.getMonthlyPremiumFrom() != null && isBlank(f.getPremiumBasis()))
            out.add(new Issue("premiumBasis", "대표 보험료를 입력하면 산정 기준도 입력해 주세요."));

        if (isBlank(f.getSourceUrl())) out.add(new Issue("sourceUrl", "출처 URL을 입력해 주세요."));
        else if (f.getSourceUrl().length() > 500) out.add(new Issue("sourceUrl", "출처 URL은 500자 이내로 입력해 주세요."));
        else if (!validHttpUrl(f.getSourceUrl())) out.add(new Issue("sourceUrl", "http 또는 https 주소 형식으로 입력해 주세요."));
        if (f.getSourceCheckedAt() == null) out.add(new Issue("sourceCheckedAt", "확인일을 입력해 주세요."));
        else if (f.getSourceCheckedAt().isAfter(LocalDate.now(clock)))
            out.add(new Issue("sourceCheckedAt", "확인일은 오늘 이후일 수 없습니다."));

        int selected = 0;
        for (int i = 0; i < f.getCoverages().size(); i++) {
            var line = f.getCoverages().get(i);
            if (!line.isSelected()) continue;
            selected++;
            money(out, "coverages[" + i + "].limitAmount", line.getLimitAmount(), "보장 한도");
            optionalLength(out, "coverages[" + i + "].note", line.getNote(), 300, "보장 비고");
        }
        if (requireCoverage && selected == 0) out.add(new Issue("coverages", "보장 항목을 1개 이상 연결해 주세요."));
        return out;
    }

    /** 금지 표현 경고(저장은 허용). */
    List<String> warnings(InsuranceProductForm f) {
        var out = new ArrayList<String>();
        scan(out, "상품명", f.getName());
        scan(out, "보험료 산정 기준", f.getPremiumBasis());
        for (var line : f.getCoverages()) if (line.isSelected()) scan(out, "보장 비고", line.getNote());
        return out;
    }

    private static void scan(List<String> out, String label, String text) {
        if (text == null) return;
        var normalized = text.replaceAll("\\s+", " ").replaceAll("[*_]", "");
        BANNED.forEach((id, p) -> {
            if (p.matcher(normalized).find())
                out.add(label + "에 문구 가이드 금지 표현(" + id + ")이 있습니다. 공시 사실만 적도록 확인해 주세요.");
        });
    }

    private static boolean validHttpUrl(String s) {
        try {
            var uri = new URI(s.trim());
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && !uri.getHost().isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static void required(List<Issue> out, String field, String v, int max, String label) {
        if (isBlank(v)) out.add(new Issue(field, label + "을(를) 입력해 주세요."));
        else if (v.length() > max) out.add(new Issue(field, label + "은(는) " + max + "자 이내로 입력해 주세요."));
    }

    private static void optionalLength(List<Issue> out, String field, String v, int max, String label) {
        if (v != null && v.length() > max) out.add(new Issue(field, label + "은(는) " + max + "자 이내로 입력해 주세요."));
    }

    private static void range(List<Issue> out, String field, Integer v, int min, int max, String label) {
        if (v != null && (v < min || v > max))
            out.add(new Issue(field, label + "은(는) " + min + " 이상 " + max + " 이하여야 합니다."));
    }

    private static void money(List<Issue> out, String field, BigDecimal v, String label) {
        if (v == null) return;
        if (v.signum() < 0) out.add(new Issue(field, label + "은(는) 0 이상이어야 합니다."));
        else if (v.compareTo(MAX_MONEY) > 0) out.add(new Issue(field, label + " 값이 너무 큽니다."));
        else if (v.scale() > 4) out.add(new Issue(field, label + "은(는) 소수 4자리 이내로 입력해 주세요."));
    }

    // ---------- 변환 ----------

    private InsuranceProductTerms termsOf(Long productId) {
        return terms.findByProductIdAndDeletedAtIsNullAndProductDeletedAtIsNull(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
    }

    private long daysSince(LocalDate checked) {
        return ChronoUnit.DAYS.between(checked, LocalDate.now(clock));
    }

    private static void applyProduct(InsuranceProduct p, InsuranceProductForm f) {
        p.setName(f.getName().trim());
        p.setProviderName(f.getProviderName().trim());
        p.setPlanCode(isBlank(f.getPlanCode()) ? null : f.getPlanCode().trim());
        p.setActive(f.isActive());
    }

    private static void applyTerms(InsuranceProductTerms t, InsuranceProductForm f) {
        t.setTargetSpecies(f.getTargetSpecies());
        t.setMinJoinAgeMonths(f.getMinJoinAgeMonths());
        t.setMaxJoinAgeMonths(f.getMaxJoinAgeMonths());
        t.setRenewalLimitAgeYears(f.getRenewalLimitAgeYears());
        t.setMonthlyPremiumFrom(money(f.getMonthlyPremiumFrom()));
        t.setPremiumBasis(isBlank(f.getPremiumBasis()) ? null : f.getPremiumBasis().trim());
        t.setCoverageRatePercent(f.getCoverageRatePercent());
        t.setDeductible(money(f.getDeductible()));
        t.setWaitingPeriodDays(f.getWaitingPeriodDays());
        t.setSourceUrl(f.getSourceUrl().trim());
        t.setSourceCheckedAt(f.getSourceCheckedAt());
    }

    private static Money money(BigDecimal v) {
        return v == null ? null : Money.builder().amount(v).currency(CURRENCY).build();
    }

    private static BigDecimal amount(Money m) {
        return m == null ? null : m.getAmount();
    }

    private void syncCoverages(InsuranceProduct product, InsuranceProductForm form, List<CoverageItem> items) {
        var byId = new HashMap<Long, CoverageItem>();
        items.forEach(i -> byId.put(i.getId(), i));
        var existing = new HashMap<Long, InsuranceProductCoverage>();
        coverages.findByProductIdOrderByCoverageItemIdAsc(product.getId())
                .forEach(c -> existing.put(c.getCoverageItem().getId(), c));
        var wanted = new HashSet<Long>();
        for (var line : form.getCoverages()) {
            if (!line.isSelected()) continue;
            wanted.add(line.getCoverageItemId());
            var row = existing.get(line.getCoverageItemId());
            if (row == null) row = InsuranceProductCoverage.builder().product(product)
                    .coverageItem(byId.get(line.getCoverageItemId())).build();
            row.setLimitAmount(money(line.getLimitAmount()));
            row.setNote(isBlank(line.getNote()) ? null : line.getNote().trim());
            coverages.save(row);
        }
        // 연결 테이블 행은 이력이 필요 없고 (product, item) 유니크라 소프트 삭제 대신 지운다.
        coverages.deleteAll(existing.entrySet().stream().filter(e -> !wanted.contains(e.getKey()))
                .map(Map.Entry::getValue).toList());
    }

    private InsuranceProductForm toForm(InsuranceProductTerms t, List<InsuranceProductCoverage> rows) {
        var p = t.getProduct();
        var f = new InsuranceProductForm();
        f.setName(p.getName());
        f.setProviderName(p.getProviderName());
        f.setPlanCode(p.getPlanCode());
        f.setActive(Boolean.TRUE.equals(p.getActive()));
        f.setTargetSpecies(t.getTargetSpecies());
        f.setMinJoinAgeMonths(t.getMinJoinAgeMonths());
        f.setMaxJoinAgeMonths(t.getMaxJoinAgeMonths());
        f.setRenewalLimitAgeYears(t.getRenewalLimitAgeYears());
        f.setMonthlyPremiumFrom(amount(t.getMonthlyPremiumFrom()));
        f.setPremiumBasis(t.getPremiumBasis());
        f.setCoverageRatePercent(t.getCoverageRatePercent());
        f.setDeductible(amount(t.getDeductible()));
        f.setWaitingPeriodDays(t.getWaitingPeriodDays());
        f.setSourceUrl(t.getSourceUrl());
        f.setSourceCheckedAt(t.getSourceCheckedAt());
        var submitted = new ArrayList<InsuranceProductForm.CoverageLine>();
        for (var r : rows) {
            var l = new InsuranceProductForm.CoverageLine();
            l.setCoverageItemId(r.getCoverageItem().getId());
            l.setSelected(true);
            l.setLimitAmount(amount(r.getLimitAmount()));
            l.setNote(r.getNote());
            submitted.add(l);
        }
        f.setCoverages(merge(submitted, catalog.findByDeletedAtIsNullOrderByIdAsc()));
        return f;
    }

    private static List<InsuranceProductForm.CoverageLine> merge(List<InsuranceProductForm.CoverageLine> submitted,
                                                                 List<CoverageItem> items) {
        var byId = new HashMap<Long, InsuranceProductForm.CoverageLine>();
        for (var l : submitted) if (l.getCoverageItemId() != null) byId.putIfAbsent(l.getCoverageItemId(), l);
        var out = new ArrayList<InsuranceProductForm.CoverageLine>();
        for (var item : items) {
            var line = byId.getOrDefault(item.getId(), new InsuranceProductForm.CoverageLine());
            line.setCoverageItemId(item.getId());
            line.setCode(item.getCode());
            line.setLabel(item.getName());
            out.add(line);
        }
        return out;
    }
}
