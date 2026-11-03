package com.mypetlog.mypetlogapi.search;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.mypetlogapi.board.controller.BoardController;
import com.mypetlog.mypetlogapi.shop.controller.ShopOrderController;
import com.mypetlog.mypetlogapi.shop.controller.ShopProductController;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {BoardController.class, ShopProductController.class, ShopOrderController.class})
public class SearchSortExceptionHandler {
    @ExceptionHandler(InvalidSearchSortException.class)
    public ResponseEntity<ApiResponse<Void>> invalidSort(InvalidSearchSortException ignored) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ErrorCode.INVALID_INPUT));
    }
}
