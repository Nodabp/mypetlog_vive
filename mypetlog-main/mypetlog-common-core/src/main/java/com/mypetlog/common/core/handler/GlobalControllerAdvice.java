package com.mypetlog.common.core.handler;

import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.LocalDateTime;

@Log4j2
@ControllerAdvice
public class GlobalControllerAdvice {

    @ModelAttribute("serverTime")
    public LocalDateTime serverTime() {
        return LocalDateTime.now();
    }
}

