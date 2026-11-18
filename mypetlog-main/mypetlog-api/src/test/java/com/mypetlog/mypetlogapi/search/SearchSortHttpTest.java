package com.mypetlog.mypetlogapi.search;

import com.mypetlog.mypetlogapi.board.controller.BoardController;
import com.mypetlog.mypetlogapi.board.service.*;
import com.mypetlog.mypetlogapi.login.UserQueryService;
import com.mypetlog.mypetlogapi.repository.boardRepository.*;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.controller.*;
import com.mypetlog.mypetlogapi.shop.service.*;
import com.querydsl.jpa.impl.JPAQueryFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real controllers and services, without a database or security filter chain. */
class SearchSortHttpTest {
    @ParameterizedTest
    @ValueSource(strings = {"/api/boards", "/api/boards/list", "/api/shop/products",
            "/api/shop/products/category/1", "/api/shop/products/category/parent",
            "/api/shop/orders/user/1", "/api/shop/orders/user/1/search"})
    void rejectsInvalidSortWith400BeforeAnyDatabaseAccess(String route) throws Exception {
        var query = mock(JPAQueryFactory.class);
        var boardRepo = mock(BoardAPIRepository.class);
        var productRepo = mock(ShopProductAPIRepository.class);
        var categoryRepo = mock(ShopCategoryAPIRepository.class);
        var orderRepo = mock(ShopOrderAPIRepository.class);
        var boards = new BoardService(boardRepo, mock(BoardCategoryAPIRepository.class),
                mock(UserAPIRepository.class), mock(BoardPetTypeAPIRepository.class), query,
                mock(BoardCommentAPIRepository.class), mock(BoardLikeAPIRepository.class));
        var products = new ShopProductService(productRepo, mock(ShopProductOptionAPIRepository.class),
                mock(ShopProductImageAPIRepository.class), categoryRepo, query,
                mock(ShopDiscountPolicyCategoryRepository.class), mock(ShopDiscountPolicyProductsRepository.class),
                mock(ShopDiscountPolicyAPIRepository.class));
        var orders = new ShopOrderService(orderRepo, mock(ShopOrderItemAPIRepository.class), query);
        var mvc = MockMvcBuilders.standaloneSetup(
                new BoardController(boards, mock(BoardFileService.class), mock(com.mypetlog.mypetlogapi.board.security.CommunityOwnership.class)),
                new ShopProductController(products, mock(ShopCategoryService.class)),
                new ShopOrderController(orders, mock(com.mypetlog.mypetlogapi.shop.security.ShopOwnership.class)))
                .setControllerAdvice(new SearchSortExceptionHandler()).build();
        mvc.perform(get(route).param("sortBy", "id INTERSECT SELECT x FROM Users x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("INTERSECT"))));
        verifyNoInteractions(query, boardRepo, productRepo, categoryRepo, orderRepo);
    }
}
