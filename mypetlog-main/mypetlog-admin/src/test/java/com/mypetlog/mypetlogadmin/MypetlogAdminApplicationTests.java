package com.mypetlog.mypetlogadmin;

import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Log4j2
// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class MypetlogAdminApplicationTests {

    @Test
    void contextLoads() {
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        String hash = "$2a$10$gMCLbKUSrnbp5j91uAA3VO20Y7LXAf4gb4P/kVdXisJUZYSqN68vq";
        String hash2 = passwordEncoder.encode("1111");
        log.info("Hash pw = {} ", hash2);
    }

}
