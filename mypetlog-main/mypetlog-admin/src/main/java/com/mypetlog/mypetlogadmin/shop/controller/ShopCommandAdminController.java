package com.mypetlog.mypetlogadmin.shop.controller;

import com.mypetlog.entity.shop.AdminCommand;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.shop.service.ShopCommandAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

/** Refund / reconcile requests and command views. The API processor does the provider calls (design section 5). */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class ShopCommandAdminController {
    private final ShopCommandAdminService service;
    private final AdminAuditService audit;

    @PostMapping("/shop/orders/{id:[0-9]+}/refund")
    public String refund(@PathVariable Long id, @RequestParam String requestKey, @RequestParam(required = false) String reason,
                         Principal principal, RedirectAttributes flash) {
        return submit(AdminCommand.Type.ORDER_REFUND, id, requestKey, reason, principal, flash);
    }

    @PostMapping("/shop/orders/{id:[0-9]+}/reconcile")
    public String reconcile(@PathVariable Long id, @RequestParam String kind, @RequestParam String requestKey,
                            Principal principal, RedirectAttributes flash) {
        var type = switch (kind) {
            case "PAYMENT" -> AdminCommand.Type.PAYMENT_RECONCILE;
            case "CANCELLATION" -> AdminCommand.Type.CANCELLATION_RECONCILE;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 대상이 올바르지 않습니다.");
        };
        return submit(type, id, requestKey, null, principal, flash);
    }

    private String submit(AdminCommand.Type type, Long orderId, String requestKey, String reason, Principal principal, RedirectAttributes flash) {
        try {
            service.request(type, orderId, requestKey, reason, audit.actor(principal.getName()));
            flash.addFlashAttribute("successMessage", "요청을 접수했습니다. 처리 결과는 명령 목록에서 확인하세요.");
        } catch (DataIntegrityViolationException duplicate) {
            // Two simultaneous submits with the same request key: the unique key kept one, so this one is a repeat.
            flash.addFlashAttribute("successMessage", "같은 요청이 이미 접수되었습니다.");
        }
        return "redirect:/admin/shop/orders/" + orderId;
    }

    @GetMapping("/commands")
    public String commands(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.list(page));
        return "shop/command-list";
    }

    @GetMapping("/shop/payment-issues")
    public String paymentIssues(Model model) {
        model.addAttribute("issues", service.paymentIssues());
        return "shop/payment-issues";
    }
}
