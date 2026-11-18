package com.mypetlog.mypetlogapi.market.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.market.MarketFavorite;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketFavoriteDTO;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketFavoriteAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class MarketFavoriteService {

    private final MarketFavoriteAPIRepository marketFavoriteAPIRepository;
    private final MarketProductAPIRepository marketProductAPIRepository;

    // 상품 찜
    public MarketFavoriteDTO addFavorite(Long productId, Users user) {
        MarketProduct product = marketProductAPIRepository.findForUpdate(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        marketFavoriteAPIRepository.findByUsersAndProduct(user, product)
                .orElseGet(() -> marketFavoriteAPIRepository.save(
                        MarketFavorite.builder()
                                .users(user)
                                .product(product)
                                .build()
                ));

        // save 후 DTO 반환
        return toDTO(product, user, true);
    }

    // 상품 찜 취소
    public MarketFavoriteDTO removeFavorite(Long productId, Users user) {
        MarketProduct product = marketProductAPIRepository.findForUpdate(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        marketFavoriteAPIRepository.findByUsersAndProduct(user, product)
                .ifPresent(marketFavoriteAPIRepository::delete);

        return toDTO(product, user, false);
    }

    // 상품 찜 상태 조회
    public MarketFavoriteDTO getFavoriteStatus(Long productId, Users user) {
        MarketProduct product = marketProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        boolean favorited = marketFavoriteAPIRepository.findByUsersAndProduct(user, product).isPresent();
        return toDTO(product, user, favorited);
    }

    // 유저가 찜한 상품 목록 조회 (페이징)
    public PageResponse<MarketFavoriteDTO> getMyFavorites(Long userId, SearchRequest request) {
        Pageable pageable = MarketPaging.FAVORITE.pageable(request);

        Page<MarketFavoriteDTO> pageData = marketFavoriteAPIRepository
                .findByUsersIdAndProductStatusNot(userId,MarketProduct.Status.HIDDEN, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "나의 찜 목록 조회 성공");
    }

    private MarketFavoriteDTO toDTO(MarketFavorite favorite) {
        long count = marketFavoriteAPIRepository.countByProduct(favorite.getProduct());

        return MarketFavoriteDTO.builder()
                .productId(favorite.getProduct().getId())
                .productTitle(favorite.getProduct().getTitle())
                .status(favorite.getProduct().getStatus().name())
                .thumbnailUrl(favorite.getProduct().getThumbnailUrl())
                .price(favorite.getProduct().getPrice().getAmount())
                .userId(favorite.getUsers().getId())
                .favorited(true)
                .favoriteCount(count)
                .build();
    }

    private MarketFavoriteDTO toDTO(MarketProduct product, Users user, boolean favorited) {
        long count = marketFavoriteAPIRepository.countByProduct(product);

        return MarketFavoriteDTO.builder()
                .productId(product.getId())
                .productTitle(product.getTitle())
                .status(product.getStatus().name())
                .thumbnailUrl(product.getThumbnailUrl())
                .price(product.getPrice().getAmount())
                .userId(user.getId())
                .favorited(favorited)
                .favoriteCount(count)
                .build();
    }
}