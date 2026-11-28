package com.mypetlog.mypetlogapi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class MypetlogApiApplicationTests {

    @Test
    void contextLoads() {
    }

}
