package com.mypetlog.mypetlogadmin.insurance.controller;

import com.mypetlog.entity.insurance.ReviewStatus;
import com.mypetlog.entity.insurance.TargetSpecies;
import com.mypetlog.mypetlogadmin.insurance.dto.InsuranceProductForm;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceProductAdminService;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceStateException;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceValidationException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 접근 권한은 AdminSecurityConfig의 /admin/** ADMIN 규칙을 그대로 따른다. */
@Controller
@RequestMapping("/admin/insurance")
@RequiredArgsConstructor
public class InsuranceAdminController {
    private final InsuranceProductAdminService service;

    @InitBinder("insuranceForm")
    void fields(WebDataBinder binder) {
        binder.setAllowedFields("name", "providerName", "planCode", "active", "targetSpecies",
                "minJoinAgeMonths", "maxJoinAgeMonths", "renewalLimitAgeYears", "monthlyPremiumFrom",
                "premiumBasis", "coverageRatePercent", "deductible", "waitingPeriodDays",
                "sourceUrl", "sourceCheckedAt",
                "coverages[*].coverageItemId", "coverages[*].selected", "coverages[*].limitAmount",
                "coverages[*].note", "_active", "_coverages[*].selected");
        binder.setAutoGrowCollectionLimit(200);
    }

    private String form(Model model, Long id) {
        model.addAttribute("productId", id);
        model.addAttribute("speciesOptions", TargetSpecies.values());
        return "insurance/insurance-form";
    }

    @GetMapping("/list")
    public String list(@RequestParam(required = false) ReviewStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.list(status, page));
        model.addAttribute("status", status);
        model.addAttribute("statuses", ReviewStatus.values());
        model.addAttribute("staleDays", InsuranceProductAdminService.STALE_DAYS);
        return "insurance/insurance-list";
    }

    @GetMapping("/{id:[0-9]+}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("product", service.detail(id));
        return "insurance/insurance-view";
    }

    @GetMapping("/create")
    public String createForm(Model model) {
        model.addAttribute("insuranceForm", service.blankForm());
        return form(model, null);
    }

    @PostMapping("/create")
    public String create(@ModelAttribute("insuranceForm") InsuranceProductForm form, BindingResult errors,
                         Model model, HttpServletResponse response, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                var saved = service.create(form);
                flash.addFlashAttribute("successMessage", "DRAFT 상태로 등록했습니다. 검토 후 승인해 주세요.");
                if (!saved.warnings().isEmpty()) flash.addFlashAttribute("warnings", saved.warnings());
                return "redirect:/admin/insurance/" + saved.id();
            } catch (InsuranceValidationException ex) {
                reject(errors, ex);
            }
        }
        response.setStatus(400);
        service.withCatalog(form);
        return form(model, null);
    }

    @GetMapping("/{id:[0-9]+}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes flash) {
        var detail = service.detail(id);
        if (detail.status() == ReviewStatus.ARCHIVED) {
            flash.addFlashAttribute("errorMessage", "보관된 상품은 수정할 수 없습니다.");
            return "redirect:/admin/insurance/" + id;
        }
        model.addAttribute("insuranceForm", detail.form());
        model.addAttribute("productStatus", detail.status());
        return form(model, id);
    }

    @PostMapping("/{id:[0-9]+}/edit")
    public String edit(@PathVariable Long id, @ModelAttribute("insuranceForm") InsuranceProductForm form,
                       BindingResult errors, Model model, HttpServletResponse response, RedirectAttributes flash) {
        var status = service.detail(id).status(); // 없는 상품은 404
        if (!errors.hasErrors()) {
            try {
                var saved = service.update(id, form);
                flash.addFlashAttribute("successMessage", "수정했습니다.");
                if (!saved.warnings().isEmpty()) flash.addFlashAttribute("warnings", saved.warnings());
                return "redirect:/admin/insurance/" + id;
            } catch (InsuranceValidationException ex) {
                reject(errors, ex);
            } catch (InsuranceStateException ex) {
                flash.addFlashAttribute("errorMessage", ex.getMessage());
                return "redirect:/admin/insurance/" + id;
            }
        }
        response.setStatus(400);
        service.withCatalog(form);
        model.addAttribute("productStatus", status);
        return form(model, id);
    }

    @PostMapping("/{id:[0-9]+}/approve")
    public String approve(@PathVariable Long id, RedirectAttributes flash) {
        try {
            service.approve(id);
            flash.addFlashAttribute("successMessage", "승인했습니다. 상품이 활성 상태이면 고객 추천에 노출됩니다.");
        } catch (InsuranceValidationException ex) {
            flash.addFlashAttribute("errorMessage", "승인할 수 없습니다: "
                    + String.join(" / ", ex.issues().stream().map(i -> i.message()).toList()));
        } catch (InsuranceStateException ex) {
            flash.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/insurance/" + id;
    }

    @PostMapping("/{id:[0-9]+}/archive")
    public String archive(@PathVariable Long id, RedirectAttributes flash) {
        try {
            service.archive(id);
            flash.addFlashAttribute("successMessage", "보관했습니다. 더 이상 고객 추천에 노출되지 않습니다.");
        } catch (InsuranceStateException ex) {
            flash.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/insurance/" + id;
    }

    private static void reject(BindingResult errors, InsuranceValidationException ex) {
        for (var issue : ex.issues()) {
            if (issue.field().equals("coverages")) errors.reject("coverages", issue.message());
            else errors.rejectValue(issue.field(), "invalid", issue.message());
        }
    }
}
