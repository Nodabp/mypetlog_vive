package com.mypetlog.mypetlogadmin.member.controller;

import com.mypetlog.mypetlogadmin.global.audit.AdminAuditService;
import com.mypetlog.mypetlogadmin.member.dto.MemberViews;
import com.mypetlog.mypetlogadmin.member.service.MemberAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/admin/member")
@RequiredArgsConstructor
public class MemberController {
    private final MemberAdminService service;
    private final AdminAuditService audit;

    @GetMapping("/list")
    public String list(@RequestParam(required = false) String keyword, @RequestParam(required = false) MemberViews.State state,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        var filter = new MemberAdminService.Filter(keyword, state);
        model.addAttribute("page", service.list(filter, page));
        model.addAttribute("filter", filter);
        model.addAttribute("states", MemberViews.State.values());
        return "member/member-list";
    }

    @GetMapping("/{id:[0-9]+}")
    public String view(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("member", service.detail(id, principal.getName()));
        model.addAttribute("logs", audit.forTarget("users", id));
        return "member/member-view";
    }

    @PostMapping("/{id:[0-9]+}/status")
    public String change(@PathVariable Long id, @RequestParam MemberViews.Action action, @RequestParam MemberViews.State expected,
                         @RequestParam(required = false) String reason, Principal principal, RedirectAttributes flash) {
        int revoked = service.change(id, action, expected, reason, audit.actor(principal.getName()));
        flash.addFlashAttribute("successMessage", "회원을 " + action.getLabel() + " 처리했습니다."
                + (revoked > 0 ? " 로그인 중이던 API 토큰 " + revoked + "개를 폐기했습니다." : ""));
        return "redirect:/admin/member/" + id;
    }
}
