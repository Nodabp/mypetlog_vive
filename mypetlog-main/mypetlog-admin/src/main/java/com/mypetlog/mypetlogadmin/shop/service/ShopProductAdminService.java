package com.mypetlog.mypetlogadmin.shop.service;

import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.shop.ShopProductOption;
import com.mypetlog.entity.shop.mapped.AdminActionLog;
import com.mypetlog.entity.shop.mapped.ShopStockHistory;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.repository.shopRepository.*;
import com.mypetlog.mypetlogadmin.shop.dto.ProductForm;
import com.mypetlog.mypetlogadmin.shop.dto.ProductViews;
import com.mypetlog.mypetlogadmin.shop.dto.StockAdjustForm;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

/**
 * Admin product and stock management (design section 6, 6.2). Money never moves here.
 * Stock changes lock one product row only and are written with ADMIN_* reasons; payment reasons
 * (HOLD_, ORDER_, RELEASE_, REFUND) are never written or edited by the admin app.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShopProductAdminService {
    public static final int PAGE_SIZE = 20;
    public static final int LOW_STOCK = 5;
    static final int MAX_DELTA = 100_000;
    static final long MAX_PRICE = 100_000_000L;
    static final int MAX_OPTIONS = 30;
    static final String TABLE = "shop_products";

    private final ShopProductAdminRepository products;
    private final ShopProductOptionAdminRepository options;
    private final ShopCategoryAdminRepository categories;
    private final ShopVendorAdminRepository vendors;
    private final ShopStockHistoryAdminRepository stockHistory;
    private final AdminAuditService audit;
    private final EntityManager em;

    public enum SortKey {RECENT, LOW_STOCK}

    @Transactional(readOnly = true)
    public Page<ProductViews.Row> list(String query, Long categoryId, Boolean active, SortKey sort, int page) {
        Specification<ShopProduct> spec = (root, q, cb) -> cb.isNull(root.get("deletedAt"));
        if (StringUtils.hasText(query)) {
            String escaped = query.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            String like = "%" + escaped + "%";
            spec = spec.and((root, q, cb) -> cb.like(cb.lower(root.get("name")), like, '\\'));
        }
        if (categoryId != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("category").get("id"), categoryId));
        if (active != null) spec = spec.and((root, q, cb) -> cb.equal(root.get("active"), active));
        var order = sort == SortKey.LOW_STOCK
                ? Sort.by(Sort.Order.asc("stock"), Sort.Order.desc("id"))
                : Sort.by(Sort.Order.desc("id"));
        return products.findAll(spec, PageRequest.of(Math.max(page, 0), PAGE_SIZE, order)).map(p -> new ProductViews.Row(
                p.getId(), p.getName(), p.getCategory().getName(), p.getVendor().getName(), amount(p.getPrice()),
                p.getStock(), Boolean.TRUE.equals(p.getActive()), p.getStock() <= LOW_STOCK));
    }

    @Transactional(readOnly = true)
    public List<ProductViews.Choice> categoryChoices() {
        return categories.findByDeletedAtIsNullOrderByNameAsc().stream().map(c -> new ProductViews.Choice(c.getId(), c.getName())).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductViews.Choice> vendorChoices() {
        return vendors.findByTypeAndApprovedTrueAndDeletedAtIsNullOrderByNameAsc("SHOP").stream()
                .map(v -> new ProductViews.Choice(v.getId(), v.getName())).toList();
    }

    @Transactional(readOnly = true)
    public ProductViews.Detail detail(Long id) {
        var p = find(id);
        var optionViews = options.findByProductIdAndDeletedAtIsNullOrderByIdAsc(id).stream()
                .map(o -> new ProductViews.Option(o.getId(), o.getName(), amount(o.getPriceDiff()), Boolean.TRUE.equals(o.getActive()))).toList();
        var history = stockHistory.findTop20ByProductIdOrderByIdDesc(id).stream()
                .map(h -> new ProductViews.StockEntry(h.getId(), h.getCreatedAt(), h.getChangeQty(), h.getReason(),
                        h.getChangedBy() == null ? "-" : h.getChangedBy().getNickname())).toList();
        return new ProductViews.Detail(p.getId(), p.getName(), p.getDescription(), p.getCategory().getName(), p.getVendor().getName(),
                amount(p.getPrice()), p.getStock(), Boolean.TRUE.equals(p.getActive()), p.getThumbnailUrl(), optionViews, history);
    }

    @Transactional(readOnly = true)
    public ProductForm editForm(Long id) {
        var p = find(id);
        var form = new ProductForm();
        form.setName(p.getName());
        form.setDescription(p.getDescription());
        form.setPrice(amount(p.getPrice()));
        form.setCategoryId(p.getCategory().getId());
        form.setVendorId(p.getVendor().getId());
        form.setActive(Boolean.TRUE.equals(p.getActive()));
        form.setInitialStock(null);
        for (var o : options.findByProductIdAndDeletedAtIsNullOrderByIdAsc(id)) {
            var row = new ProductForm.OptionRow();
            row.setId(o.getId());
            row.setName(o.getName());
            row.setPriceDiff(amount(o.getPriceDiff()));
            row.setActive(Boolean.TRUE.equals(o.getActive()));
            form.getOptions().add(row);
        }
        return form;
    }

    public Long create(ProductForm form, Users admin) {
        validate(form, true);
        var product = products.save(ShopProduct.builder()
                .name(form.getName().trim()).description(blankToNull(form.getDescription()))
                .price(krw(form.getPrice())).stock(form.getInitialStock())
                .category(categories.getReferenceById(form.getCategoryId())).vendor(vendors.getReferenceById(form.getVendorId()))
                .active(form.isActive()).build());
        saveOptions(product, form);
        if (form.getInitialStock() > 0) history(product, form.getInitialStock(), "ADMIN_RESTOCK", admin);
        audit.record(admin, AdminActionLog.ActionType.CREATE, TABLE, product.getId(),
                "상품 등록: " + product.getName() + ", 가격 " + form.getPrice() + ", 초기 재고 " + form.getInitialStock());
        return product.getId();
    }

    public void update(Long id, ProductForm form, Users admin) {
        var product = find(id);
        validate(form, false);
        var before = product.getName() + "/" + amount(product.getPrice()) + "/" + product.getActive();
        product.setName(form.getName().trim());
        product.setDescription(blankToNull(form.getDescription()));
        product.setPrice(krw(form.getPrice()));
        product.setCategory(categories.getReferenceById(form.getCategoryId()));
        product.setVendor(vendors.getReferenceById(form.getVendorId()));
        product.setActive(form.isActive());
        saveOptions(product, form);
        audit.record(admin, AdminActionLog.ActionType.UPDATE, TABLE, id,
                "상품 수정: " + before + " -> " + product.getName() + "/" + form.getPrice() + "/" + form.isActive()
                        + ", 옵션 " + form.getOptions().size() + "개");
    }

    /** Stopping sales only blocks new payments; approvals already in progress keep their hold. */
    public void setActive(Long id, boolean active, Users admin) {
        var product = find(id);
        if (Boolean.valueOf(active).equals(product.getActive())) return;
        product.setActive(active);
        audit.record(admin, AdminActionLog.ActionType.UPDATE, TABLE, id, active ? "판매 재개" : "판매 중지");
    }

    public int adjustStock(Long id, StockAdjustForm form, Users admin) {
        var reason = form.getReason();
        Integer delta = form.getDelta();
        if (reason == null || delta == null || delta == 0 || Math.abs((long) delta) > MAX_DELTA
                || (reason == StockAdjustForm.Reason.RESTOCK && delta < 0) || (reason == StockAdjustForm.Reason.DAMAGE && delta > 0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "증감 수량을 확인해 주세요. 입고는 양수, 파손·분실은 음수이고 모두 1~" + MAX_DELTA + " 범위입니다.");
        var product = products.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
        // Re-read under the lock: the payment flow may have changed stock since this context loaded it.
        em.refresh(product, LockModeType.PESSIMISTIC_WRITE);
        long next = (long) product.getStock() + delta;
        if (next < 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "재고가 0보다 작아집니다. 현재 재고: " + product.getStock());
        product.setStock((int) next);
        history(product, delta, "ADMIN_" + reason.name(), admin);
        audit.record(admin, AdminActionLog.ActionType.UPDATE, TABLE, id, "재고 조정(" + reason + "): " + (delta > 0 ? "+" : "") + delta + " -> " + next);
        return (int) next;
    }

    private void saveOptions(ShopProduct product, ProductForm form) {
        var existing = new HashMap<Long, ShopProductOption>();
        for (var o : options.findByProductIdAndDeletedAtIsNullOrderByIdAsc(product.getId())) existing.put(o.getId(), o);
        for (var row : form.getOptions()) {
            if (row.getId() != null) {
                var option = existing.get(row.getId());
                if (option == null) throw new ShopValidationException(Map.of("options", "다른 상품의 옵션은 수정할 수 없습니다."));
                option.setName(row.getName().trim());
                option.setPriceDiff(krw(row.getPriceDiff()));
                option.setActive(row.isActive());
            } else {
                // Option stock is not used by the order flow (product-level stock only).
                options.save(ShopProductOption.builder().product(product).name(row.getName().trim())
                        .priceDiff(krw(row.getPriceDiff())).stock(0).active(row.isActive()).build());
            }
        }
    }

    private void validate(ProductForm form, boolean creating) {
        var errors = new LinkedHashMap<String, String>();
        // Blank new option rows are ignored (the form always renders spare rows).
        form.getOptions().removeIf(o -> o.getId() == null && !StringUtils.hasText(o.getName()) && o.getPriceDiff() == null);
        if (!StringUtils.hasText(form.getName()) || form.getName().trim().length() > 150) errors.put("name", "상품명은 1~150자입니다.");
        if (form.getDescription() != null && form.getDescription().length() > 4000) errors.put("description", "설명은 4000자 이하입니다.");
        if (form.getPrice() == null || form.getPrice() < 0 || form.getPrice() > MAX_PRICE) errors.put("price", "가격은 0~100,000,000원입니다.");
        if (form.getCategoryId() == null || categories.findById(form.getCategoryId()).filter(c -> c.getDeletedAt() == null).isEmpty())
            errors.put("categoryId", "카테고리를 선택해 주세요.");
        if (form.getVendorId() == null || vendorChoices().stream().noneMatch(v -> v.id().equals(form.getVendorId())))
            errors.put("vendorId", "승인된 쇼핑 업체를 선택해 주세요.");
        if (creating && (form.getInitialStock() == null || form.getInitialStock() < 0 || form.getInitialStock() > MAX_DELTA))
            errors.put("initialStock", "초기 재고는 0~100,000입니다.");
        if (form.getOptions().size() > MAX_OPTIONS) errors.put("options", "옵션은 " + MAX_OPTIONS + "개까지입니다.");
        for (var o : form.getOptions()) {
            if (!StringUtils.hasText(o.getName()) || o.getName().trim().length() > 100
                    || o.getPriceDiff() == null || o.getPriceDiff() < 0 || o.getPriceDiff() > 10_000_000L) {
                errors.put("options", "옵션 이름(1~100자)과 추가 금액(0~10,000,000원)을 확인해 주세요.");
                break;
            }
        }
        if (!errors.isEmpty()) throw new ShopValidationException(errors);
    }

    private ShopProduct find(Long id) {
        return products.findByIdAndDeletedAtIsNull(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
    }

    private void history(ShopProduct product, int change, String reason, Users admin) {
        stockHistory.save(ShopStockHistory.builder().product(product).changeQty(change).reason(reason).changedBy(admin).build());
    }

    private static Money krw(Long value) {return new Money(BigDecimal.valueOf(value), "KRW");}
    private static long amount(Money money) {return money == null || money.getAmount() == null ? 0 : money.getAmount().longValue();}
    private static String blankToNull(String value) {return StringUtils.hasText(value) ? value.trim() : null;}
}
