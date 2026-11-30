package com.mypetlog.mypetlogadmin.shop.controller;

import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.shop.service.ShopOrderAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class ShopOrderAdminController {
    private final ShopOrderAdminService service;
    private final AdminAuditService audit;
    private final com.mypetlog.mypetlogadmin.shop.service.ShopCommandAdminService commandService;

    @GetMapping("/shop/orders")
    public String list(@RequestParam(required = false) ShopOrder.Status status,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) String orderId, @RequestParam(required = false) String receiverName,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        var filter = new ShopOrderAdminService.Filter(status, from, to, orderId, receiverName);
        model.addAttribute("page", service.list(filter, page));
        model.addAttribute("filter", filter);
        model.addAttribute("statuses", ShopOrder.Status.values());
        return "shop/order-list";
    }

    @GetMapping("/shop/orders/{id:[0-9]+}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("order", service.detail(id));
        model.addAttribute("logs", audit.forTarget("shop_orders", id));
        model.addAttribute("commands", commandService.forOrder(id));
        // One key per rendered page: a double click or a browser resubmit repeats the key and is stored once.
        model.addAttribute("requestKey", java.util.UUID.randomUUID().toString());
        return "shop/order-view";
    }

    @PostMapping("/shop/orders/{id:[0-9]+}/status")
    public String advance(@PathVariable Long id, @RequestParam ShopOrder.Status expected,
                          @RequestParam(required = false) String courier, @RequestParam(required = false) String trackingNumber,
                          Principal principal, RedirectAttributes flash) {
        var next = service.advance(id, expected, courier, trackingNumber, audit.actor(principal.getName()));
        flash.addFlashAttribute("successMessage", "주문 상태를 " + next + "(으)로 바꿨습니다.");
        return "redirect:/admin/shop/orders/" + id;
    }

    @GetMapping("/action-logs")
    public String actionLogs(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", audit.list(page));
        return "shop/action-log-list";
    }
}
