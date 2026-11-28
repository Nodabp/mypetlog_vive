package com.mypetlog.mypetlogadmin.insurance.controller;

import com.mypetlog.entity.insurance.ReviewVisibility;
import com.mypetlog.mypetlogadmin.insurance.service.InsuranceReviewAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 접근 권한은 AdminSecurityConfig의 /admin/** ADMIN 규칙을 그대로 따른다. */
@Controller
@RequestMapping("/admin/insurance/reviews")
@RequiredArgsConstructor
public class InsuranceReviewAdminController {
    private final InsuranceReviewAdminService service;

    @GetMapping({"", "/list"})
    public String list(@RequestParam(required = false) ReviewVisibility visibility,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", service.list(visibility, page));
        model.addAttribute("visibility", visibility);
        model.addAttribute("visibilities", ReviewVisibility.values());
        return "insurance/insurance-review-list";
    }

    @PostMapping("/{id:[0-9]+}/toggle-visibility")
    public String toggleVisibility(@PathVariable Long id,
                                   @RequestParam(required = false) ReviewVisibility filterVisibility,
                                   @RequestParam(defaultValue = "0") int page,
                                   RedirectAttributes flash) {
        ReviewVisibility next = service.toggleVisibility(id);
        flash.addFlashAttribute("successMessage",
                next == ReviewVisibility.HIDDEN
                        ? "후기를 숨김 처리했습니다. 고객 화면과 집계에서 제외됩니다."
                        : "후기를 공개 처리했습니다. 고객 화면과 집계에 반영됩니다.");
        if (filterVisibility != null) {
            flash.addAttribute("visibility", filterVisibility);
        }
        if (page > 0) {
            flash.addAttribute("page", page);
        }
        return "redirect:/admin/insurance/reviews";
    }
}
