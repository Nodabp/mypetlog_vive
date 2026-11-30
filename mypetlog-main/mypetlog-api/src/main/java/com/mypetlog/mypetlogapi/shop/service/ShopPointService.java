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
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class ShopPointService {

    private final ShopPointAPIRepository pointRepo;
    private final ShopPointHistoryAPIRepository historyRepo;
    private final UserQueryService userQueryService;
    private final jakarta.persistence.EntityManager entityManager;

    private java.util.Optional<ShopPoint> lockedPoint(Long userId) {
        var result=pointRepo.findForUpdateByUserId(userId);
        result.ifPresent(point->entityManager.refresh(point,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE));
        return result;
    }

    /** Applies the point reversal of a cancellation. Unpaid: in the cancel transaction. Paid: after the provider confirmed the refund. */
    public void refundOrderPoints(ShopOrder order) {settleOrderPoints(order,true);}

    /** Same checks as {@link #refundOrderPoints} without changing anything; run before the provider refund call. */
    public void verifyOrderPointsRefundable(ShopOrder order) {settleOrderPoints(order,false);}

    private void settleOrderPoints(ShopOrder order,boolean apply) {
        var point=lockedPoint(order.getUsers().getId()).orElse(null);
        long used=0,earned=0;
        try {
            for(var entry:historyRepo.findByOrderId(order.getId())) {
                if(entry.getUser()==null || !order.getUsers().getId().equals(entry.getUser().getId())
                        || entry.getAmount()==null || entry.getAmount()<0) throw review();
                if(entry.getType()==ShopPointHistory.Type.USE) used=Math.addExact(used,entry.getAmount());
                else if(entry.getType()==ShopPointHistory.Type.EARN) earned=Math.addExact(earned,entry.getAmount());
                else throw review();
            }
            long requested=order.getUsedPoint()==null?0:order.getUsedPoint();
            if(requested<0 || used!=requested) throw review();
            if(point==null) {if(used!=0 || earned!=0) throw review();return;}
            if(point.getBalance()==null || point.getBalance()<0) throw review();
            long restored=Math.subtractExact(Math.addExact(point.getBalance(),used),earned);
            if(restored<0) throw review();
            if(!apply) return;
            point.setBalance(restored);pointRepo.save(point);
            if(used>0) historyRepo.save(ShopPointHistory.builder().user(order.getUsers()).order(order)
                    .type(ShopPointHistory.Type.EARN).amount(used).description("주문 취소 - 사용 포인트 복원").build());
            if(earned>0) historyRepo.save(ShopPointHistory.builder().user(order.getUsers()).order(order)
                    .type(ShopPointHistory.Type.EXPIRE).amount(earned).description("주문 취소 - 적립 포인트 회수").build());
        } catch(ArithmeticException exception) {throw review();}
    }

    private CustomException review(){return new CustomException(ErrorCode.REFUND_REVIEW_REQUIRED);}

    public void prepareOrderReward(ShopOrder order,long reward) {
        try {
            long used=0;
            for(var entry:historyRepo.findByOrderId(order.getId())) {
                if(entry.getUser()==null || !order.getUsers().getId().equals(entry.getUser().getId())
                        || entry.getType()!=ShopPointHistory.Type.USE || entry.getAmount()==null || entry.getAmount()<0)
                    throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
                used=Math.addExact(used,entry.getAmount());
            }
            if(used!=(order.getUsedPoint()==null?0:order.getUsedPoint()) || reward<0)
                throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
            var point=lockedPoint(order.getUsers().getId()).orElseGet(()->pointRepo.saveAndFlush(
                    ShopPoint.builder().user(order.getUsers()).balance(0L).build()));
            if(point.getBalance()==null || point.getBalance()<0 || Math.addExact(point.getBalance(),reward)<0)
                throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);
        } catch(ArithmeticException exception){throw new CustomException(ErrorCode.PAYMENT_REVIEW_REQUIRED);}
    }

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
        ShopPoint point = lockedPoint(userId)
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
        ShopPoint point = lockedPoint(userId)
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
        ShopPoint point = lockedPoint(userId)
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
