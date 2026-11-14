package com.mypetlog.mypetlogapi.search;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.board.QBoard;
import com.mypetlog.entity.shop.QShopOrder;
import com.mypetlog.entity.shop.QShopProduct;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.impl.JPAQuery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Map;

import static java.util.Map.entry;

/** Public sort keys resolve exclusively to application-owned, typed paths. */
public enum SearchSortPolicy {
    BOARD(Map.ofEntries(
            entry("id", QBoard.board.id),
            entry("createdAt", QBoard.board.createdAt),
            entry("updatedAt", QBoard.board.updatedAt),
            entry("title", QBoard.board.title),
            entry("viewCount", QBoard.board.viewCount),
            entry("likeCount", QBoard.board.likeCount),
            entry("commentCount", QBoard.board.commentCount))),
    COMMENT(Map.ofEntries(
            entry("id", com.mypetlog.entity.board.QBoardComment.boardComment.id),
            entry("createdAt", com.mypetlog.entity.board.QBoardComment.boardComment.createdAt),
            entry("updatedAt", com.mypetlog.entity.board.QBoardComment.boardComment.updatedAt),
            entry("content", com.mypetlog.entity.board.QBoardComment.boardComment.content))),
    PRODUCT(Map.ofEntries(
            entry("id", QShopProduct.shopProduct.id),
            entry("createdAt", QShopProduct.shopProduct.createdAt),
            entry("updatedAt", QShopProduct.shopProduct.updatedAt),
            entry("name", QShopProduct.shopProduct.name),
            entry("price.amount", QShopProduct.shopProduct.price.amount),
            entry("stock", QShopProduct.shopProduct.stock),
            entry("active", QShopProduct.shopProduct.active))),
    REVIEW(Map.ofEntries(
            entry("id", com.mypetlog.entity.shop.QShopReview.shopReview.id),
            entry("createdAt", com.mypetlog.entity.shop.QShopReview.shopReview.createdAt),
            entry("updatedAt", com.mypetlog.entity.shop.QShopReview.shopReview.updatedAt),
            entry("rating", com.mypetlog.entity.shop.QShopReview.shopReview.rating),
            entry("content", com.mypetlog.entity.shop.QShopReview.shopReview.content))),
    ORDER(Map.ofEntries(
            entry("id", QShopOrder.shopOrder.id),
            entry("createdAt", QShopOrder.shopOrder.createdAt),
            entry("updatedAt", QShopOrder.shopOrder.updatedAt),
            entry("totalAmount.amount", QShopOrder.shopOrder.totalAmount.amount),
            entry("discountAmount.amount", QShopOrder.shopOrder.discountAmount.amount),
            entry("usedPoint", QShopOrder.shopOrder.usedPoint),
            entry("status", QShopOrder.shopOrder.status),
            entry("receiverName", QShopOrder.shopOrder.receiverName)));

    private final Map<String, ComparableExpressionBase<?>> fields;

    SearchSortPolicy(Map<String, ComparableExpressionBase<?>> fields) {
        this.fields = fields;
    }

    public Pageable pageable(SearchRequest request) {
        if ((this==BOARD || this==COMMENT) && (request.getPage()==null || request.getPage()<1 || request.getSize()==null || request.getSize()<1 || request.getSize()>100))
            throw new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT);
        expression(request.getSortBy());
        return PaginationUtils.createPageable(request.getPage(), request.getSize(),
                request.getSortBy(), Boolean.TRUE.equals(request.getAsc()));
    }

    public void apply(JPAQuery<?> query, Sort sort) {
        for (Sort.Order order : sort) {
            var path = expression(order.getProperty());
            query.orderBy(order.isAscending() ? path.asc() : path.desc());
        }
    }

    private ComparableExpressionBase<?> expression(String field) {
        if (field == null || !fields.containsKey(field)) {
            throw new InvalidSearchSortException();
        }
        return fields.get(field);
    }
}
