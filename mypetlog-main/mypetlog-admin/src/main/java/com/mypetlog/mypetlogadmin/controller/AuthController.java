package com.mypetlog.mypetlogadmin.controller;

import com.mypetlog.mypetlogadmin.login.security.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

}
