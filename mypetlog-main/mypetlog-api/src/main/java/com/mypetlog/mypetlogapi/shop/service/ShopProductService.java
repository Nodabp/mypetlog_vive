package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.shop.*;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopSearchRequest;
import com.mypetlog.mypetlogapi.shop.util.DiscountPolicyCalculator;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopProductService {

    private final ShopProductAPIRepository shopProductAPIRepository;
    private final ShopProductOptionAPIRepository shopProductOptionAPIRepository;
    private final ShopProductImageAPIRepository shopProductImageAPIRepository;
    private final ShopCategoryAPIRepository categoryAPIRepository;
    private final JPAQueryFactory queryFactory;

    private final ShopDiscountPolicyCategoryRepository shopDiscountPolicyCategoryRepository;
    private final ShopDiscountPolicyProductsRepository shopDiscountPolicyProductsRepository;
    private final ShopDiscountPolicyAPIRepository shopDiscountPolicyAPIRepository;




    public PageResponse<ShopProductDTO> getAllActiveProducts(SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());
        Page<ShopProductDTO> pageData = shopProductAPIRepository.findByActiveTrue(pageable)
                .map(this::toDTOWithExtras);
        return PaginationUtils.toPageResponse(pageData, "전체 상품 조회 성공");
    }

    public PageResponse<ShopProductDTO> getProductsByCategory(Long categoryId, SearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<ShopProductDTO> pageData = shopProductAPIRepository
                .findByCategoryId(categoryId, pageable)
                .map(this::toDTOWithExtras);

        return PaginationUtils.toPageResponse(pageData, "카테고리별 상품 조회 성공");
    }

    public ShopProductDTO getProductById(Long id) {
        ShopProduct product = shopProductAPIRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        // 옵션/이미지 별도 조회
        List<ShopProductOption> options = shopProductOptionAPIRepository.findByProductIdAndActiveTrue(id);
        List<ShopProductImage> images = shopProductImageAPIRepository.findByProductId(id);

        return toDTOWithExtras(product, options, images);
    }

    private ShopProductDTO toDTOWithExtras(ShopProduct product) {
        // 옵션/이미지 없을 때는 빈 리스트
        List<ShopProductOption> options = shopProductOptionAPIRepository.findByProductIdAndActiveTrue(product.getId());
        List<ShopProductImage> images = shopProductImageAPIRepository.findByProductId(product.getId());

        return toDTOWithExtras(product, options, images);
    }

    private ShopProductDTO toDTOWithExtras(ShopProduct product, List<ShopProductOption> options, List<ShopProductImage> images) {

        List<ShopDiscountPolicy> allPolicies = shopDiscountPolicyAPIRepository.findAllByActive(true);
        List<ShopDiscountPolicyProduct> productPolicyMappings = shopDiscountPolicyProductsRepository.findAll();
        List<ShopDiscountPolicyCategory> categoryPolicyMappings = shopDiscountPolicyCategoryRepository.findAll();

        BigDecimal basePrice = product.getPrice() != null ? product.getPrice().getAmount() : BigDecimal.ZERO;
        Long productId = product.getId();
        Long categoryId = product.getCategory() != null ? product.getCategory().getId() : null;

        // 정책 조회
        Optional<ShopDiscountPolicy> policyOpt = DiscountPolicyCalculator.findApplicablePolicy(
                productId,
                categoryId,
                allPolicies,
                productPolicyMappings,
                categoryPolicyMappings
        );

        // 할인 계산
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal discountRate = null;
        String discountType = null;

        if (policyOpt.isPresent()) {
            ShopDiscountPolicy policy = policyOpt.get();
            discountType = policy.getDiscountType().name(); // "FIXED" or "PERCENT"

            if (policy.getDiscountType() == ShopDiscountPolicy.DiscountType.PERCENT) {
                discountRate = policy.getDiscountValue().getAmount(); // 예: 10
                discountAmount = basePrice.multiply(discountRate)
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            } else {
                discountAmount = policy.getDiscountValue().getAmount(); // 예: 1000
            }
        }

        BigDecimal finalPrice = basePrice.subtract(discountAmount);

        return ShopProductDTO.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(basePrice)
                .stock(product.getStock())
                .thumbnailUrl(product.getThumbnailUrl())
                .active(product.getActive())
                .categoryId(categoryId)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .options(options.stream().map(opt ->
                                ShopProductDTO.OptionDTO.builder()
                                        .id(opt.getId())
                                        .name(opt.getName())
                                        .priceDiff(opt.getPriceDiff() != null ? opt.getPriceDiff().getAmount() : null)
                                        .stock(opt.getStock())
                                        .build())
                        .collect(Collectors.toList()))
                .imageUrls(images.stream().map(ShopProductImage::getImageUrl).collect(Collectors.toList()))
                .finalPrice(finalPrice)
                .discountAmount(discountAmount)
                .discountRate(discountRate)
                .discountType(discountType)
                .discountSource(policyOpt.map(p -> {
                    boolean isProductPolicy = productPolicyMappings.stream()
                            .anyMatch(m -> m.getId().getProductId().equals(productId) && m.getId().getPolicyId().equals(p.getId()));
                    return isProductPolicy ? "PRODUCT" : "CATEGORY";
                }).orElse(null))
                .build();
    }

    public PageResponse<ShopProductDTO> searchProductsByCategory(Long parentCategoryId, ShopSearchRequest request) {
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        // 카테고리 ID 목록 조회
        List<Long> categoryIds = (parentCategoryId == null)
                ? categoryAPIRepository.findAll().stream().map(ShopCategory::getId).toList()
                : categoryAPIRepository.findByParentId(parentCategoryId).stream().map(ShopCategory::getId).toList();

        QShopProduct product = QShopProduct.shopProduct;
        BooleanBuilder builder = new BooleanBuilder();

        // 카테고리 조건
        builder.and(product.category.id.in(categoryIds));

        // 검색어 조건
        if (StringUtils.hasText(request.getKeyword())) {
            builder.and(product.name.containsIgnoreCase(request.getKeyword()));
        }

        // 금액 조건
        if (request.getMinAmount() != null) {
            builder.and(product.price.amount.goe(request.getMinAmount()));
        }
        if (request.getMaxAmount() != null) {
            builder.and(product.price.amount.loe(request.getMaxAmount()));
        }

        // 쿼리 실행
        JPAQuery<ShopProduct> query = queryFactory
                .selectFrom(product)
                .where(builder)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize());

        // 정렬 처리
        for (Sort.Order order : pageable.getSort()) {
            PathBuilder<ShopProduct> pathBuilder = new PathBuilder<>(ShopProduct.class, "shopProduct");
            query.orderBy(order.isAscending()
                    ? pathBuilder.getComparable(order.getProperty(), Comparable.class).asc()
                    : pathBuilder.getComparable(order.getProperty(), Comparable.class).desc());
        }

        // 결과 매핑
        List<ShopProductDTO> content = query.fetch().stream()
                .map(this::toDTOWithExtras)
                .toList();

        long total = Optional.ofNullable(
                queryFactory.select(product.count())
                        .from(product)
                        .where(builder)
                        .fetchOne()
        ).orElse(0L); // NPE 방지!

        return PaginationUtils.toPageResponse(content, pageable , total, "상품 검색 성공");
    }
}
