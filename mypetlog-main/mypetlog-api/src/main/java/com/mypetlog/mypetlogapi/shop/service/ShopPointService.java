package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.shop.ShopOrder;
import com.mypetlog.entity.shop.point.ShopPoint;
import com.mypetlog.entity.shop.point.ShopPointHistory;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopPointAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopPointHistoryAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopPointDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopPointHistoryDTO;
import com.mypetlog.mypetlogapi.login.UserQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ShopPointService {

    private final ShopPointAPIRepository pointRepo;
    private final ShopPointHistoryAPIRepository historyRepo;
    private final UserQueryService userQueryService;

    // 현재 사용자 포인트 조회
    public ShopPointDTO getPointBalance(Long userId) {
        Long balance = pointRepo.findByUserId(userId)
                .map(ShopPoint::getBalance)
                .orElse(0L);

        return ShopPointDTO.builder()
                .userId(userId)
                .balance(balance)
                .build();
    }

    // 포인트 적립 (주문 기준)
    public void earnPoint(Long userId, Long amount, String description, ShopOrder order) {
        Users user = userQueryService.getCurrentUser(userId);
        ShopPoint point = pointRepo.findByUserId(userId)
                .orElseGet(() -> ShopPoint.builder().user(user).balance(0L).build());

        point.setBalance(point.getBalance() + amount);
        pointRepo.save(point);

        historyRepo.save(
                ShopPointHistory.builder()
                        .user(user)
                        .type(ShopPointHistory.Type.EARN)
                        .amount(amount)
                        .description(description)
                        .order(order)
                        .build()
        );
    }

    // 포인트 사용
    public void usePoint(Long userId, Long amount, String description, ShopOrder order) {
        ShopPoint point = pointRepo.findByUserId(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.INSUFFICIENT_POINT));

        if (point.getBalance() < amount) {
            throw new CustomException(ErrorCode.INSUFFICIENT_POINT);
        }

        point.setBalance(point.getBalance() - amount);
        pointRepo.save(point);

        historyRepo.save(
                ShopPointHistory.builder()
                        .user(point.getUser())
                        .type(ShopPointHistory.Type.USE)
                        .amount(amount)
                        .description(description)
                        .order(order)
                        .build()
        );
    }

    // 포인트 취소/회수 (주문 취소 시)
    public void cancelPoint(Long userId, Long amount, String description, ShopOrder order) {
        Users user = userQueryService.getCurrentUser(userId);
        ShopPoint point = pointRepo.findByUserId(userId)
                .orElseGet(() -> ShopPoint.builder().user(user).balance(0L).build());

        point.setBalance(point.getBalance() + amount);
        pointRepo.save(point);

        historyRepo.save(
                ShopPointHistory.builder()
                        .user(user)
                        .type(ShopPointHistory.Type.EXPIRE) // 주문 취소 회수용
                        .amount(amount)
                        .description(description)
                        .order(order)
                        .build()
        );
    }

    // 사용자 포인트 히스토리 조회
    public List<ShopPointHistoryDTO> getPointHistory(Long userId) {
        return historyRepo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(h -> ShopPointHistoryDTO.builder()
                        .id(h.getId())
                        .userId(h.getUser().getId())
                        .type(h.getType().name())
                        .amount(h.getAmount())
                        .description(h.getDescription())
                        .orderId(h.getOrder() != null ? h.getOrder().getId() : null)
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }
}