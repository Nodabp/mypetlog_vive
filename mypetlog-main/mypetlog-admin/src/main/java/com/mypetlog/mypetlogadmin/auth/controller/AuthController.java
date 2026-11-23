package com.mypetlog.mypetlogadmin.auth.controller;

import com.mypetlog.mypetlogadmin.auth.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

}
