package com.mypetlog.mypetlogapi;


import com.mypetlog.entity.board.QBoard;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@Log4j2
// Legacy test: needs a live MySQL with pre-seeded data. Run only when a DB is provided.
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest
class PublicTest {
    @PersistenceContext
    EntityManager em;

    @Test
    void EnTest() {
        JPAQueryFactory jpaQueryFactory = new JPAQueryFactory(em);
        QBoard board = QBoard.board;

        List<String> titles = jpaQueryFactory
                .select(board.title)
                .from(board)
                .fetch();

        System.out.println("Board titles: " + titles);
    }
}
