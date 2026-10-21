package com.mypetlog.mypetlogapi;


import com.mypetlog.entity.board.QBoard;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@Log4j2
@SpringBootTest
class PublicTest {
    @Value("${com.mypetlog.tossSecretKey}")
    private String tossSecretKey;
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