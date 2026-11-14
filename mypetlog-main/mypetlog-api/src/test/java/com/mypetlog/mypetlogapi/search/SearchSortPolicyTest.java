package com.mypetlog.mypetlogapi.search;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.querydsl.core.types.Order;
import com.querydsl.jpa.impl.JPAQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SearchSortPolicyTest {
    @Test
    void dependencyRejectsSpacedDynamicPathBeforeQueryExecution() {
        var path = new com.querydsl.core.types.dsl.PathBuilder<>(Object.class, "entity");
        assertDoesNotThrow(() -> path.get("id"));
        assertThrows(IllegalStateException.class, () -> path.get("id desc"));
    }

    @ParameterizedTest
    @EnumSource(SearchSortPolicy.class)
    void rejectsUntrustedFieldsBeforeCreatingPageable(SearchSortPolicy policy) {
        for (String field : List.of("", " ", "unknown", "CreatedAt", "id desc", "id;select 1",
                "id,(select 1)", "id\n", "id\u0000", "author.passwordHash", "users.email",
                "id INTERSECT SELECT x FROM Users x", "lower(title)", "id.asc()")) {
            var request = new SearchRequest();
            request.setSortBy(field);
            var error = assertThrows(InvalidSearchSortException.class, () -> policy.pageable(request));
            assertFalse(error.getMessage().contains(field.isBlank() ? "unknown" : field));
        }
        var request = new SearchRequest();
        request.setSortBy(null);
        assertThrows(InvalidSearchSortException.class, () -> policy.pageable(request));
    }

    @ParameterizedTest
    @EnumSource(SearchSortPolicy.class)
    void typedOrderRetainsDirectionAndPaging(SearchSortPolicy policy) {
        for (boolean asc : List.of(true, false)) {
            var request = new SearchRequest(3, 7, "id", asc);
            var pageable = policy.pageable(request);
            assertEquals(2, pageable.getPageNumber());
            assertEquals(14, pageable.getOffset());
            assertEquals(7, pageable.getPageSize());
            var query = new JPAQuery<>();
            policy.apply(query, pageable.getSort());
            var order = query.getMetadata().getOrderBy().get(0);
            assertEquals(asc ? Order.ASC : Order.DESC, order.getOrder());
            assertTrue(order.getTarget().toString().endsWith(".id"));
        }
    }

    @ParameterizedTest
    @EnumSource(SearchSortPolicy.class)
    void defaultsAndNullDirectionRemainUsable(SearchSortPolicy policy) {
        var request = new SearchRequest();
        request.setPage(null);
        request.setSize(-1);
        request.setAsc(null);
        if (policy == SearchSortPolicy.BOARD || policy == SearchSortPolicy.COMMENT) {
            assertThrows(com.mypetlog.common.core.error.CustomException.class, () -> policy.pageable(request));
            return;
        }
        var pageable = policy.pageable(request);
        assertEquals(0, pageable.getPageNumber());
        assertEquals(10, pageable.getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getSort().getOrderFor("createdAt").getDirection());
    }

    @ParameterizedTest
    @EnumSource(SearchSortPolicy.class)
    void applyAlsoRejectsUnvalidatedSort(SearchSortPolicy policy) {
        var query = new JPAQuery<>();
        assertThrows(InvalidSearchSortException.class, () -> policy.apply(query, Sort.by("id desc")));
        assertTrue(query.getMetadata().getOrderBy().isEmpty());
    }

    @Test
    void nestedMoneyPathsAreExplicitAndDomainSpecific() {
        var request = new SearchRequest(1, 10, "price.amount", true);
        var query = new JPAQuery<>();
        SearchSortPolicy.PRODUCT.apply(query, SearchSortPolicy.PRODUCT.pageable(request).getSort());
        assertEquals("shopProduct.price.amount", query.getMetadata().getOrderBy().get(0).getTarget().toString());
        assertThrows(InvalidSearchSortException.class, () -> SearchSortPolicy.BOARD.pageable(request));
        assertThrows(InvalidSearchSortException.class, () -> SearchSortPolicy.ORDER.pageable(request));
    }
}
