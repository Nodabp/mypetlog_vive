package com.mypetlog.mypetlogapi.repository.loginRepository;

import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@Log4j2
// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class UserAPIRepositoryTest {

    @Autowired
    UserAPIRepository userAPIRepository;

    @Test
    void findUserWithRoles() {
       var a = userAPIRepository.findUserWithRoles("user01@example.com");
//        userAPIRepository.findUserWithRoles("user");

        log.info(a);
    }
}