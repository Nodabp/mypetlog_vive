package com.mypetlog.mypetlogadmin.member.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin/member")
public class MemberController {

    @GetMapping("/list")
    public String list(){



        return "/member/member-list";
    }
    @PostMapping("/add")
    public String add(){
        return "/member/member-add";
    }
}
