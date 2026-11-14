package com.mypetlog.mypetlogapi.market.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.market.MarketTransaction;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.market.dto.MarketTransactionDTO;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserRoleRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketTransactionAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class MarketTransactionService {
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private MarketProduct lockProduct(Long productId) {
        var product=marketProductAPIRepository.findForUpdate(productId).orElseThrow(()->new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        entityManager.refresh(product);
        return product;
    }

    private final MarketTransactionAPIRepository marketTransactionAPIRepository;
    private final MarketProductAPIRepository marketProductAPIRepository;
    private final UserRoleRepository userRoleRepository;

    // 거래 요청
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public MarketTransactionDTO requestTransaction(Long productId, Users buyer, String note) {
        if(note!=null && note.length()>400) throw new CustomException(ErrorCode.INVALID_INPUT);
        MarketProduct product = lockProduct(productId);
        if(product.getSeller().getId().equals(buyer.getId())) throw new CustomException(ErrorCode.NO_PERMISSION);
        var existing=marketTransactionAPIRepository.findFirstByProductIdAndBuyerIdAndStatusIn(productId,buyer.getId(),
                java.util.List.of(MarketTransaction.Status.REQUESTED,MarketTransaction.Status.CONFIRMED));
        if(existing.isPresent()) return toDTO(existing.get());
        if(product.getStatus()!=MarketProduct.Status.ACTIVE) throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
        var price=product.getPrice();
        MarketTransaction tx = marketTransactionAPIRepository.save(
                MarketTransaction.builder().product(product).buyer(buyer)
                        .agreedPrice(new com.mypetlog.entity.embed.Money(price.getAmount(),price.getCurrency()))
                        .status(MarketTransaction.Status.REQUESTED).note(note).build());

        return toDTO(tx);
    }

    // 거래 상태 변경
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public MarketTransactionDTO updateTransactionStatus(Long transactionId, MarketTransaction.Status status, Users user) {
        var snapshot=marketTransactionAPIRepository.findById(transactionId)
                .orElseThrow(()->new CustomException(ErrorCode.TRANSACTION_NOT_FOUND));
        MarketProduct product=lockProduct(snapshot.getProduct().getId());
        MarketTransaction transaction=marketTransactionAPIRepository.findForUpdate(transactionId)
                .orElseThrow(()->new CustomException(ErrorCode.TRANSACTION_NOT_FOUND));
        entityManager.refresh(transaction);
        boolean admin=userRoleRepository.existsAdminRoleByUser(user);
        boolean buyer=transaction.getBuyer().getId().equals(user.getId());
        boolean seller=product.getSeller().getId().equals(user.getId());
        if(!buyer && !seller && !admin) throw new CustomException(ErrorCode.NO_PERMISSION);
        if(status==MarketTransaction.Status.PAID || status==null) throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
        if((status==MarketTransaction.Status.CANCELED || status==MarketTransaction.Status.REQUESTED) ? !buyer && !admin : !seller && !admin)
            throw new CustomException(ErrorCode.NO_PERMISSION);
        var previous=transaction.getStatus();
        if(previous==status) return toDTO(transaction);
        switch(status) {
            case CONFIRMED -> {
                if(previous!=MarketTransaction.Status.REQUESTED || product.getStatus()!=MarketProduct.Status.ACTIVE)
                    throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
                product.setStatus(MarketProduct.Status.RESERVED);
            }
            case COMPLETED -> {
                if(previous!=MarketTransaction.Status.CONFIRMED || product.getStatus()!=MarketProduct.Status.RESERVED)
                    throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
                product.setStatus(MarketProduct.Status.SOLD);
            }
            case CANCELED -> {
                if(previous!=MarketTransaction.Status.REQUESTED && previous!=MarketTransaction.Status.CONFIRMED)
                    throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
                if(previous==MarketTransaction.Status.CONFIRMED) {
                    if(product.getStatus()!=MarketProduct.Status.RESERVED) throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
                    product.setStatus(MarketProduct.Status.ACTIVE);
                }
            }
            default -> throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
        }
        transaction.setStatus(status);
        return toDTO(transaction);
    }

    // 거래 단건 조회
    public MarketTransactionDTO getTransaction(Long transactionId) {
        MarketTransaction tx = marketTransactionAPIRepository.findById(transactionId)
                .orElseThrow(() -> new CustomException(ErrorCode.TRANSACTION_NOT_FOUND));
        return toDTO(tx);
    }

    // 구매자 기준 거래 목록 조회 (페이징)
    public PageResponse<MarketTransactionDTO> getMyTransactions(Long buyerId, SearchRequest request) {
        Pageable pageable = MarketPaging.TRANSACTION.pageable(request);

        Page<MarketTransactionDTO> pageData = marketTransactionAPIRepository.findByBuyerId(buyerId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "나의 거래 목록 조회 성공");
    }

    public PageResponse<MarketTransactionDTO> getSellingTransactions(Long sellerId, SearchRequest request) {
        var page=marketTransactionAPIRepository.findByProductSellerId(sellerId,MarketPaging.TRANSACTION.pageable(request)).map(this::toDTO);
        return PaginationUtils.toPageResponse(page,"판매 요청 조회 성공");
    }
    private MarketTransactionDTO toDTO(MarketTransaction tx) {
        return MarketTransactionDTO.builder()
                .transactionId(tx.getId())
                .productId(tx.getProduct().getId())
                .productTitle(tx.getProduct().getTitle())
                .productStatus(tx.getProduct().getStatus().name())
                .sellerId(tx.getProduct().getSeller().getId())
                .sellerName(tx.getProduct().getSeller().getNickname())
                .buyerId(tx.getBuyer().getId())
                .buyerName(tx.getBuyer().getNickname())
                .agreedPrice(tx.getAgreedPrice().getAmount())
                .status(tx.getStatus().name())
                .note(tx.getNote())
                .build();
    }
}