package com.mypetlog.mypetlogadmin.shop.controller;

import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.shop.dto.ProductForm;
import com.mypetlog.mypetlogadmin.shop.dto.StockAdjustForm;
import com.mypetlog.mypetlogadmin.shop.service.ShopProductAdminService;
import com.mypetlog.mypetlogadmin.shop.service.ShopValidationException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/** 접근 권한은 AdminSecurityConfig의 /admin/** ADMIN 규칙을 따르고, 모든 POST는 CSRF 토큰이 필요하다. */
@Controller
@RequestMapping("/admin/shop/products")
@RequiredArgsConstructor
public class ShopProductAdminController {
    private static final int SPARE_OPTION_ROWS = 3;
    private final ShopProductAdminService service;
    private final AdminAuditService audit;

    @InitBinder("productForm")
    void productFields(WebDataBinder binder) {
        binder.setAllowedFields("name", "description", "price", "categoryId", "vendorId", "active", "_active", "initialStock",
                "options[*].id", "options[*].name", "options[*].priceDiff", "options[*].active", "_options[*].active");
        binder.setAutoGrowCollectionLimit(40);
    }

    @InitBinder("stockAdjustForm")
    void stockFields(WebDataBinder binder) {binder.setAllowedFields("reason", "delta");}

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) Boolean active,
                       @RequestParam(defaultValue = "RECENT") ShopProductAdminService.SortKey sort,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.list(q, categoryId, active, sort, page));
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("active", active);
        model.addAttribute("sort", sort);
        model.addAttribute("categories", service.categoryChoices());
        model.addAttribute("lowStock", ShopProductAdminService.LOW_STOCK);
        return "shop/product-list";
    }

    @GetMapping("/{id:[0-9]+}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("product", service.detail(id));
        model.addAttribute("stockAdjustForm", new StockAdjustForm());
        model.addAttribute("reasons", StockAdjustForm.Reason.values());
        model.addAttribute("logs", audit.forTarget("shop_products", id));
        return "shop/product-view";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        return form(model, new ProductForm(), null);
    }

    @PostMapping("/new")
    public String create(@ModelAttribute("productForm") ProductForm form, Principal principal, Model model,
                         HttpServletResponse response, RedirectAttributes flash) {
        try {
            var id = service.create(form, audit.actor(principal.getName()));
            flash.addFlashAttribute("successMessage", "상품을 등록했습니다.");
            return "redirect:/admin/shop/products/" + id;
        } catch (ShopValidationException ex) {
            response.setStatus(400);
            model.addAttribute("fieldErrors", ex.errors());
            return form(model, form, null);
        }
    }

    @GetMapping("/{id:[0-9]+}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        return form(model, service.editForm(id), id);
    }

    @PostMapping("/{id:[0-9]+}/edit")
    public String edit(@PathVariable Long id, @ModelAttribute("productForm") ProductForm form, Principal principal, Model model,
                       HttpServletResponse response, RedirectAttributes flash) {
        try {
            service.update(id, form, audit.actor(principal.getName()));
            flash.addFlashAttribute("successMessage", "상품을 수정했습니다.");
            return "redirect:/admin/shop/products/" + id;
        } catch (ShopValidationException ex) {
            response.setStatus(400);
            model.addAttribute("fieldErrors", ex.errors());
            return form(model, form, id);
        }
    }

    @PostMapping("/{id:[0-9]+}/active")
    public String active(@PathVariable Long id, @RequestParam boolean active, Principal principal, RedirectAttributes flash) {
        service.setActive(id, active, audit.actor(principal.getName()));
        flash.addFlashAttribute("successMessage", active ? "판매를 재개했습니다." : "판매를 중지했습니다. 진행 중인 결제에는 영향이 없습니다.");
        return "redirect:/admin/shop/products/" + id;
    }

    @PostMapping("/{id:[0-9]+}/stock")
    public String stock(@PathVariable Long id, @ModelAttribute("stockAdjustForm") StockAdjustForm form, Principal principal,
                        RedirectAttributes flash) {
        int stock = service.adjustStock(id, form, audit.actor(principal.getName()));
        flash.addFlashAttribute("successMessage", "재고를 조정했습니다. 현재 재고: " + stock);
        return "redirect:/admin/shop/products/" + id;
    }

    private String form(Model model, ProductForm form, Long id) {
        while (form.getOptions().stream().filter(o -> o.getId() == null).count() < SPARE_OPTION_ROWS)
            form.getOptions().add(new ProductForm.OptionRow());
        model.addAttribute("productForm", form);
        model.addAttribute("productId", id);
        model.addAttribute("categories", service.categoryChoices());
        model.addAttribute("vendors", service.vendorChoices());
        return "shop/product-form";
    }
}
