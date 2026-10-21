package com.mypetlog.mypetlogapi.market.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.market.MarketFavorite;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.UserRole;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketProductDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserRoleRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketCommentAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketFavoriteAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketTransactionAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Transactional
public class MarketProductService {

    private final MarketProductAPIRepository marketProductAPIRepository;
    private final MarketCommentAPIRepository marketCommentAPIRepository;
    private final MarketFavoriteAPIRepository marketFavoriteAPIRepository;
    private final MarketTransactionAPIRepository marketTransactionAPIRepository;
    private final MarketFileService marketFileService;
    private final UserRoleRepository userRoleRepository;

    private MarketProductDTO toDTO(MarketProduct product) {
        return MarketProductDTO.builder()
                .id(product.getId())
                .sellerId(product.getSeller().getId())
                .sellerName(product.getSeller().getNickname())
                .title(product.getTitle())
                .description(product.getDescription())
                .price(product.getPrice() != null ? product.getPrice().getAmount() : null)
                .conditionGrade(product.getConditionGrade())
                .status(product.getStatus().name())
                .thumbnailUrl(product.getThumbnailUrl())
                .build();
    }

    public MarketProductDTO getProduct(Long productId) {
        MarketProduct product = marketProductAPIRepository.findByIdWithSeller(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        return toDTO(product);
    }

    public MarketProductDTO createProduct(MarketProduct product) {
        MarketProduct saved = marketProductAPIRepository.save(product);
        return toDTO(saved);
    }

    @Transactional
    public MarketProductDTO updateProduct(Long productId, MarketProduct updateData, Users user) {
        MarketProduct product = marketProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        // 권한 체크 (판매자 OR ADMIN)
        boolean isAdmin = userRoleRepository.findByUsersId(user.getId())
                .stream()
                .map(UserRole::getRole)
                .anyMatch(r -> r.getCode().equals("ADMIN"));

        if (!product.getSeller().getId().equals(user.getId()) && !isAdmin) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }

        product.setTitle(updateData.getTitle());
        product.setDescription(updateData.getDescription());
        product.setPrice(updateData.getPrice());
        product.setConditionGrade(updateData.getConditionGrade());
        product.setStatus(updateData.getStatus());
        product.setThumbnailUrl(updateData.getThumbnailUrl());

        // save 후 DTO 반환
        MarketProduct updated = marketProductAPIRepository.save(product);
        return toDTO(updated);
    }

    @Transactional
    public void deleteProduct(Long productId, Users user) {
        MarketProduct product = marketProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        // 권한 체크 (판매자 OR ADMIN)
        boolean isAdmin = userRoleRepository.findByUsersId(user.getId())
                .stream()
                .map(UserRole::getRole)
                .anyMatch(r -> r.getCode().equals("ADMIN"));

        if (!product.getSeller().getId().equals(user.getId()) && !isAdmin) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }

        marketCommentAPIRepository.deleteByProduct(product);
        marketFavoriteAPIRepository.deleteByProduct(product);
        marketTransactionAPIRepository.deleteByProduct(product);
        marketFileService.deleteFilesByProductId(productId);

        marketProductAPIRepository.delete(product);
    }

    public boolean toggleFavorite(Long productId, Users user) {
        MarketProduct product = marketProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        boolean exists = marketFavoriteAPIRepository.existsByUsersAndProduct(user, product);
        if (exists) {
            marketFavoriteAPIRepository.deleteByUsersAndProduct(user, product);
            return false;
        } else {
            marketFavoriteAPIRepository.save(MarketFavorite.builder().users(user).product(product).build());
            return true;
        }
    }

    // 페이징 조회
    public PageResponse<MarketProductDTO> getAllProducts(SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<MarketProductDTO> pageData = marketProductAPIRepository.findAll(pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "전체 상품 조회 성공");
    }

    public PageResponse<MarketProductDTO> getProductsByStatus(MarketProduct.Status status, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<MarketProductDTO> pageData = marketProductAPIRepository.findByStatus(status, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "상태별 상품 조회 성공");
    }

    public PageResponse<MarketProductDTO> getProductsBySeller(Long sellerId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<MarketProductDTO> pageData = marketProductAPIRepository.findBySellerId(sellerId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "판매자 상품 조회 성공");
    }

    public PageResponse<MarketProductDTO> searchProducts(String keyword, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<MarketProductDTO> pageData = marketProductAPIRepository
                .findByTitleContainingIgnoreCase(keyword, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "상품 제목 검색 성공");
    }
}


