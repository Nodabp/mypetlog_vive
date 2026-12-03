package com.mypetlog.mypetlogadmin.stats.controller;

import com.mypetlog.mypetlogadmin.stats.service.AdminStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class StatsAdminController {
    private final AdminStatsService service;

    @GetMapping("/stats")
    public String stats(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        Model model) {
        var period = AdminStatsService.period(from, to, LocalDate.now());
        model.addAttribute("report", service.report(period));
        return "stats/stats";
    }
}
