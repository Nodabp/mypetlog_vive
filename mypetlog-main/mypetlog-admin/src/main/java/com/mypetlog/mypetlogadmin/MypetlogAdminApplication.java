package com.mypetlog.mypetlogadmin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;


@SpringBootApplication(scanBasePackages = "com.mypetlog")
@EntityScan(basePackages = "com.mypetlog")
public class MypetlogAdminApplication {
    public static void main(String[] args) {
        SpringApplication.run(MypetlogAdminApplication.class, args);
    }
}
