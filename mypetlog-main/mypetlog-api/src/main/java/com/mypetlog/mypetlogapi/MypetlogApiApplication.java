package com.mypetlog.mypetlogapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;


@SpringBootApplication(scanBasePackages = "com.mypetlog")
@EntityScan(basePackages = "com.mypetlog")
public class MypetlogApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(MypetlogApiApplication.class, args);
    }

}
