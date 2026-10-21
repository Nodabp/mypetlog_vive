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
public class MarketTransactionService {

    private final MarketTransactionAPIRepository marketTransactionAPIRepository;
    private final MarketProductAPIRepository marketProductAPIRepository;
    private final UserRoleRepository userRoleRepository;

    // 거래 요청
    @Transactional
    public MarketTransactionDTO requestTransaction(Long productId, Users buyer, String note) {
        MarketProduct product = marketProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));

        MarketTransaction tx = marketTransactionAPIRepository.save(
                MarketTransaction.builder()
                        .product(product)
                        .buyer(buyer)
                        .agreedPrice(product.getPrice())
                        .status(MarketTransaction.Status.REQUESTED)
                        .note(note)
                        .build()
        );

        return toDTO(tx);
    }

    // 거래 상태 변경
    @Transactional
    public MarketTransactionDTO updateTransactionStatus(Long transactionId, MarketTransaction.Status status, Users user) {
        MarketTransaction transaction = marketTransactionAPIRepository.findById(transactionId)
                .orElseThrow(() -> new CustomException(ErrorCode.TRANSACTION_NOT_FOUND));

        boolean isAdmin = userRoleRepository.existsAdminRoleByUser(user);

        if (!transaction.getBuyer().getId().equals(user.getId()) && !isAdmin) {
            throw new CustomException(ErrorCode.NO_PERMISSION);
        }

        transaction.setStatus(status);
        marketTransactionAPIRepository.save(transaction);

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
        Pageable pageable = PaginationUtils.createPageable(
                request.getPage(), request.getSize(), request.getSortBy(), request.getAsc());

        Page<MarketTransactionDTO> pageData = marketTransactionAPIRepository.findByBuyerId(buyerId, pageable)
                .map(this::toDTO);

        return PaginationUtils.toPageResponse(pageData, "나의 거래 목록 조회 성공");
    }

    private MarketTransactionDTO toDTO(MarketTransaction tx) {
        return MarketTransactionDTO.builder()
                .transactionId(tx.getId())
                .productId(tx.getProduct().getId())
                .productTitle(tx.getProduct().getTitle())
                .buyerId(tx.getBuyer().getId())
                .buyerName(tx.getBuyer().getNickname())
                .agreedPrice(tx.getAgreedPrice().getAmount())
                .status(tx.getStatus().name())
                .note(tx.getNote())
                .build();
    }
}