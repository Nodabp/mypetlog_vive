package com.mypetlog.mypetlogadmin.login.security;

import com.mypetlog.mypetlogadmin.repository.user.UserAdminRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.stereotype.Service;

@Log4j2
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserAdminRepository usersRepository;

}