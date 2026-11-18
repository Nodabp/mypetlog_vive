package com.mypetlog.mypetlogapi.search;

import com.mypetlog.entity.board.*;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.board.dto.BoardSearchRequest;
import com.mypetlog.mypetlogapi.board.service.BoardService;
import com.mypetlog.mypetlogapi.shop.dto.ShopSearchRequest;
import com.mypetlog.mypetlogapi.shop.dto.order.ShopOrderSearchRequest;
import com.mypetlog.mypetlogapi.shop.service.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_AUTH_TESTS", matches = "true")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Transactional
class LocalSearchSortIntegrationTest {
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL"))) {
            throw new IllegalStateException("Search tests require the dedicated local DB");
        }
    }
    @Autowired EntityManager em;
    @Autowired BoardService boards;
    @Autowired ShopProductService products;
    @Autowired ShopOrderService orders;

    @Test
    void boardSortDirectionAndPageOffsetsUseOnlySyntheticRows() {
        var owner = Users.builder().email("sort-" + UUID.randomUUID() + "@example.invalid")
                .nickname("sort-fixture").enabled(true).locked(false).build();
        em.persist(owner);
        var category = BoardCategory.builder().name("sort-" + UUID.randomUUID()).build();
        em.persist(category);
        for (String title : List.of("B synthetic", "A synthetic")) {
            em.persist(Board.builder().author(owner).category(category).title(title).content("synthetic")
                    .viewCount(0L).likeCount(0L).commentCount(0L).build());
        }
        em.flush();
        var request = new BoardSearchRequest();
        request.setSortBy("title"); request.setAsc(true); request.setSize(1);
        var first = boards.searchBoards(null, category.getId(), request);
        assertEquals(2, first.getTotalElements());
        assertEquals("A synthetic", first.getContent().get(0).getTitle());
        request.setPage(2);
        assertEquals("B synthetic", boards.searchBoards(null, category.getId(), request).getContent().get(0).getTitle());
        request.setPage(1); request.setAsc(false);
        assertEquals("B synthetic", boards.searchMyBoards(owner.getId(), request).getContent().get(0).getTitle());
    }

    @Test
    void everyBoardSortPathCompilesAgainstTheRealSchema() {
        for (String key : List.of("id", "createdAt", "updatedAt", "title", "viewCount", "likeCount", "commentCount")) {
            var request = new BoardSearchRequest(); request.setSortBy(key);
            assertEquals(0, boards.searchMyBoards(Long.MAX_VALUE, request).getTotalElements());
        }
    }

    @Test
    void everyProductSortPathCompilesAgainstTheRealSchema() {
        for (String key : List.of("id", "createdAt", "updatedAt", "name", "price.amount", "stock", "active")) {
            var request = new ShopSearchRequest(); request.setSortBy(key);
            assertEquals(0, products.searchProductsByCategory(Long.MAX_VALUE, request).getTotalElements());
        }
    }

    @Test
    void everyOrderSortPathCompilesAgainstTheRealSchema() {
        for (String key : List.of("id", "createdAt", "updatedAt", "totalAmount.amount", "discountAmount.amount", "usedPoint", "status", "receiverName")) {
            var request = new ShopOrderSearchRequest(); request.setSortBy(key);
            assertEquals(0, orders.searchOrders(Long.MAX_VALUE, request).getTotalElements());
        }
    }
}
