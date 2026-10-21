package com.mypetlog.mypetlogadmin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LayOutController {

    @GetMapping("/")
    public String index(){
        /* 여기에 그냥 대시보드 */
        return "index";
    }
    @GetMapping("/index2")
    public String index2(){
        return "index_temp";
    }

    @GetMapping("/login")
    public String login(){
        return "auth/login";
    }
    @GetMapping("/logout")
    public String logout(){
        return "auth/logout";
    }
    @GetMapping("/member/mem1")
    public String member(){
        return "member/mem1";
    }
    @GetMapping("/community/community1")
    public String comu1(){
        /* 커뮤니티 레이아웃*/
        return "community/community1";
    }
    @GetMapping("/market/market1")
    public String market(){
        return "market/market1";
    }
    @GetMapping("/shop/shop1")
    public String shop(){
        return "shop/shop1";
    }
    @GetMapping("/insurance/insurance1")
    public String insurance1(){
        return "insurance/insurance1";
    }
    @GetMapping("/hospital/hospital1")
    public String hospital1(){
        return "hospital/hospital1";
    }
    @GetMapping("location/location1")
    public String location1(){
        return "location/location1";
    }
    @GetMapping("/stat/stat1")
    public String stat1(){
        return "stat/stat1";
    }
    @GetMapping("/setting/setting1")
    public String setting1(){
        return "setting/setting1";
    }
    @GetMapping("/403")
    public String error403(){
        return "error/403";
    }
    @GetMapping("/404")
    public String error404(){
        return "error/404";
    }
}
