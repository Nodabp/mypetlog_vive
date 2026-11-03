package com.mypetlog.mypetlogapi.shop.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Money;
import com.mypetlog.entity.shop.ShopCartItem;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.shop.ShopProductOption;
import com.mypetlog.entity.shop.discount.ShopDiscountPolicy;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyCategory;
import com.mypetlog.entity.shop.mapped.ShopDiscountPolicyProduct;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.shop.dto.CartSummaryDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopCartItemDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopCartItemOrderDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.cart.CartReqDTO;
import com.mypetlog.mypetlogapi.shop.dto.cart.CartResDTO;
import com.mypetlog.mypetlogapi.shop.util.DiscountCalculator;
import com.mypetlog.mypetlogapi.shop.util.DiscountResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ShopCartItemService {

    private final ShopCartItemAPIRepository shopCartItemAPIRepository;
    private final ShopProductAPIRepository shopProductAPIRepository;
    private final ShopProductOptionAPIRepository shopProductOptionAPIRepository;
    private final UserAPIRepository userAPIRepository;
    private final ObjectMapper objectMapper;

    private final ShopDiscountPolicyCategoryRepository shopDiscountPolicyCategoryRepository;
    private final ShopDiscountPolicyProductsRepository shopDiscountPolicyProductsRepository;
    private final ShopDiscountPolicyAPIRepository shopDiscountPolicyAPIRepository;

    public CartResDTO addCartItem2(CartReqDTO dto) {
        Users user = userAPIRepository.findById(dto.getUserId())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        ShopProduct product = shopProductAPIRepository.findById(dto.getProductId())
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        List<ShopProductOption> options = shopProductOptionAPIRepository.findByProductIdAndActiveTrue(product.getId());
        boolean isOptionRequired = !options.isEmpty();
        if (!isOptionRequired && dto.getOptionId() != null)
            throw new CustomException(ErrorCode.PRODUCT_OPTION_NOT_FOUND);

        ShopProductOption option = null;
        Optional<ShopCartItem> existingItem;

        if (isOptionRequired) {
            if (dto.getOptionId() == null) {
                throw new CustomException(ErrorCode.PRODUCT_OPTION_NOT_FOUND);
            }

            option = shopProductOptionAPIRepository.findById(dto.getOptionId())
                    .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_OPTION_NOT_FOUND));
            if (!product.getId().equals(option.getProduct().getId()) || !Boolean.TRUE.equals(option.getActive()))
                throw new CustomException(ErrorCode.PRODUCT_OPTION_NOT_FOUND);

            existingItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionId(dto.getUserId(), product.getId(), option.getId());
        } else {
            existingItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionIdIsNull(dto.getUserId(), product.getId());
        }

        ShopCartItem cartItem;
        if (existingItem.isPresent()) {
            cartItem = existingItem.get();
            long newQty = (long) cartItem.getQuantity() + dto.getQuantity();
            if (newQty > product.getStock()) throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);
            cartItem.setQuantity((int) newQty);
        } else {
            if (dto.getQuantity() > product.getStock()) throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);
            cartItem = ShopCartItem.builder()
                    .users(user)
                    .product(product)
                    .option(option)
                    .quantity(dto.getQuantity())
                    .build();
        }

        shopCartItemAPIRepository.save(cartItem);

        DiscountResult discount = DiscountCalculator.calculateDiscount(
                product.getPrice().getAmount(), product, option, cartItem.getQuantity(),
                shopDiscountPolicyAPIRepository.findAllByActive(true),
                shopDiscountPolicyProductsRepository.findAll(),
                shopDiscountPolicyCategoryRepository.findAll()
        );

        return CartResDTO.builder()
                .id(cartItem.getId())
                .productId(product.getId())
                .productName(product.getName())
                .optionId(option != null ? option.getId() : null)
                .optionName(option != null ? option.getName() : null)
                .quantity(cartItem.getQuantity())
                .price(new Money(discount.getOriginalPrice(), product.getPrice().getCurrency()))
                .finalPrice(new Money(discount.getFinalPrice(), product.getPrice().getCurrency()))
                .discountAmount(discount.getDiscountAmount())
                .discountRate(discount.getDiscountRate())
                .discountType(discount.getDiscountType())
                .discountSource(discount.getDiscountSource())
                .imageUrl(product.getThumbnailUrl())
                .build();
    }

    /* 단건 조회 (현제 쓸일 없음)*/
    public CartResDTO getCartItem(Long userId, Long productId, Long optionId) {

        ShopCartItem cartItem;

        if (optionId != null) {
            cartItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionId(userId, productId, optionId)
                    .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        } else {
            cartItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionIdIsNull(userId, productId)
                    .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        }

        ShopProduct product = cartItem.getProduct();
        ShopProductOption option = cartItem.getOption();

        BigDecimal basePrice = product.getPrice().getAmount();
        BigDecimal optionPrice = option != null ? option.getPriceDiff().getAmount() : BigDecimal.ZERO;
        BigDecimal totalPrice = (basePrice.add(optionPrice)).multiply(BigDecimal.valueOf(cartItem.getQuantity()));
        Money price = new Money(totalPrice, product.getPrice().getCurrency());

        return CartResDTO.builder()
                .id(cartItem.getId())
                .productId(product.getId())
                .productName(product.getName())
                .optionName(option != null ? option.getName() : null)
                .quantity(cartItem.getQuantity())
                .price(price)
                .build();
    }

    /* 전체 조회 */
    public List<CartResDTO> getAllCartItems(Long userId) {
        List<ShopCartItem> items = shopCartItemAPIRepository.findByUsersId(userId);

        List<ShopDiscountPolicy> allPolicies = shopDiscountPolicyAPIRepository.findAllByActive(true);
        List<ShopDiscountPolicyProduct> productPolicyMappings = shopDiscountPolicyProductsRepository.findAll();
        List<ShopDiscountPolicyCategory> categoryPolicyMappings = shopDiscountPolicyCategoryRepository.findAll();

        return items.stream().map(cartItem -> {
            ShopProduct product = cartItem.getProduct();
            ShopProductOption option = cartItem.getOption();

            DiscountResult discount = DiscountCalculator.calculateDiscount(
                    product.getPrice().getAmount(), product, option, cartItem.getQuantity(),
                    allPolicies, productPolicyMappings, categoryPolicyMappings
            );

            return CartResDTO.builder()
                    .id(cartItem.getId())
                    .productId(product.getId())
                    .productName(product.getName())
                    .optionId(option != null ? option.getId() : null)
                    .optionName(option != null ? option.getName() : null)
                    .quantity(cartItem.getQuantity())
                    .price(new Money(discount.getOriginalPrice(), product.getPrice().getCurrency()))
                    .finalPrice(new Money(discount.getFinalPrice(), product.getPrice().getCurrency()))
                    .discountAmount(discount.getDiscountAmount())
                    .discountRate(discount.getDiscountRate())
                    .discountType(discount.getDiscountType())
                    .discountSource(discount.getDiscountSource())
                    .imageUrl(product.getThumbnailUrl())
                    .build();
        }).collect(Collectors.toList());
    }

    public CartResDTO modifyCartItem(CartReqDTO dto) {
        ShopCartItem cartItem;

        if (dto.getOptionId() != null) {
            cartItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionId(dto.getUserId(), dto.getProductId(), Long.valueOf(dto.getOptionId()))
                    .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        } else {
            cartItem = shopCartItemAPIRepository
                    .findByUsersIdAndProductIdAndOptionIdIsNull(dto.getUserId(), dto.getProductId())
                    .orElseThrow(() -> new CustomException(ErrorCode.CART_ITEM_NOT_FOUND));
        }

        ShopProduct product = cartItem.getProduct();
        if (dto.getQuantity() > product.getStock()) throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);

        cartItem.setQuantity(dto.getQuantity());
        shopCartItemAPIRepository.save(cartItem);

        ShopProductOption option = cartItem.getOption();

        DiscountResult discount = DiscountCalculator.calculateDiscount(
                product.getPrice().getAmount(), product, option, cartItem.getQuantity(),
                shopDiscountPolicyAPIRepository.findAllByActive(true),
                shopDiscountPolicyProductsRepository.findAll(),
                shopDiscountPolicyCategoryRepository.findAll()
        );

        return CartResDTO.builder()
                .id(cartItem.getId())
                .productId(product.getId())
                .productName(product.getName())
                .optionId(option != null ? option.getId() : null)
                .optionName(option != null ? option.getName() : null)
                .quantity(cartItem.getQuantity())
                .price(new Money(discount.getOriginalPrice(), product.getPrice().getCurrency()))
                .finalPrice(new Money(discount.getFinalPrice(), product.getPrice().getCurrency()))
                .discountAmount(discount.getDiscountAmount())
                .discountRate(discount.getDiscountRate())
                .discountType(discount.getDiscountType())
                .discountSource(discount.getDiscountSource())
                .imageUrl(product.getThumbnailUrl())
                .build();
    }
    public void removeCartItem(long cartId) {
        if(!shopCartItemAPIRepository.existsById(cartId)) throw new CustomException(ErrorCode.CART_ITEM_NOT_FOUND);
        shopCartItemAPIRepository.deleteById(cartId);
    }

    public CartSummaryDTO calculateCartSummary(Long userId) {
        List<ShopCartItem> items = shopCartItemAPIRepository.findByUsersId(userId);

        int totalQuantity = items.stream().mapToInt(ShopCartItem::getQuantity).sum();
        Money totalAmount = items.stream()
                .map(this::calculateItemTotal)
                .reduce(new Money(BigDecimal.ZERO, "KRW"), this::addMoney);

        List<ShopCartItemDTO> dtoList = items.stream()
                .map(this::toDTOWithOptionJson)
                .collect(Collectors.toList());

        return CartSummaryDTO.builder()
                .items(dtoList)
                .totalQuantity(totalQuantity)
                .totalAmount(totalAmount)
                .build();
    }

    public CartSummaryDTO addCartItem(Long userId, ShopCartItemOrderDTO dto) {

        Users user = userAPIRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        ShopProduct product = shopProductAPIRepository.findById(dto.getProductId())
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        List<Long> optionIds = parseOptionIds(dto.getOptionJsonSnapshot());
        ShopProductOption firstOption = null;
        if (!optionIds.isEmpty()) {
            firstOption = shopProductOptionAPIRepository.findById(Math.toIntExact(optionIds.get(0)))
                    .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_OPTION_NOT_FOUND));
        }

        Optional<ShopCartItem> existingItem = shopCartItemAPIRepository
                .findByUsersIdAndProductId(userId, product.getId());

        ShopCartItem cartItem;
        if (existingItem.isPresent()) {
            cartItem = existingItem.get();
            int newQty = cartItem.getQuantity() + dto.getQuantity();
            if (newQty > product.getStock())
                throw new CustomException(ErrorCode.INSUFFICIENT_STOCK);

            cartItem.setQuantity(newQty);
            cartItem.setOption(firstOption);
        } else {
            cartItem = ShopCartItem.builder()
                    .users(user)
                    .product(product)
                    .quantity(dto.getQuantity())
                    .option(firstOption)
                    .build();
        }

        shopCartItemAPIRepository.save(cartItem);
        return calculateCartSummary(userId);
    }

    public CartSummaryDTO removeCartItem(Long userId, Long productId) {
        int deleted = shopCartItemAPIRepository.deleteByUsersIdAndProductId(userId, productId);
        if (deleted == 0) throw new CustomException(ErrorCode.CART_ITEM_NOT_FOUND);
        return calculateCartSummary(userId);
    }

    public CartSummaryDTO clearCart(Long userId) {
        shopCartItemAPIRepository.deleteByUsersId(userId);
        return calculateCartSummary(userId);
    }

    /* 로직 */
    private ShopCartItemDTO toDTOWithOptionJson(ShopCartItem item) {
        Map<String, String> optionMap = new LinkedHashMap<>();
        if (item.getOption() != null) {
            List<ShopProductOption> options = shopProductOptionAPIRepository.findByProductIdAndActiveTrue(item.getProduct().getId());
            for (ShopProductOption opt : options) {
                optionMap.put(opt.getName(), opt.getPriceDiff().getAmount().toString());
            }
        }

        return ShopCartItemDTO.builder()
                .id(item.getId())
                .productId(item.getProduct().getId())
                .productName(item.getProduct().getName())
                .quantity(item.getQuantity())
                .stock(item.getProduct().getStock())
                .price(calculateItemTotal(item)) // 옵션 포함 총액
                .optionJsonSnapshot(optionMap)
                .build();
    }
    private Money calculateItemTotal(ShopCartItem item) {
        BigDecimal baseAmount = item.getProduct().getPrice().getAmount();
        BigDecimal optionTotal = BigDecimal.ZERO;

        List<ShopProductOption> options = shopProductOptionAPIRepository.findByProductIdAndActiveTrue(item.getProduct().getId());
        for (ShopProductOption opt : options) {
            optionTotal = optionTotal.add(opt.getPriceDiff().getAmount());
        }

        BigDecimal totalAmount = (baseAmount.add(optionTotal)).multiply(BigDecimal.valueOf(item.getQuantity()));
        return new Money(totalAmount, item.getProduct().getPrice().getCurrency());
    }
    private Money addMoney(Money m1, Money m2) {
        return new Money(m1.getAmount().add(m2.getAmount()), m1.getCurrency());
    }
    private List<Long> parseOptionIds(String json) {
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {
            });
        } catch (Exception e) {
            throw new CustomException(ErrorCode.INVALID_OPTION_JSON);
        }
    }


}
