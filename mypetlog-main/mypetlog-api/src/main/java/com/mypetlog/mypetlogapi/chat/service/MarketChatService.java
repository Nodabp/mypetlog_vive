package com.mypetlog.mypetlogapi.chat.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.chat.ChatMessage;
import com.mypetlog.entity.chat.ChatParticipant;
import com.mypetlog.entity.chat.ChatRoom;
import com.mypetlog.entity.market.MarketProduct;
import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogapi.chat.dto.MarketChatDTO.*;
import com.mypetlog.mypetlogapi.chat.realtime.MarketChatRealtime.MessageSaved;
import com.mypetlog.mypetlogapi.chat.realtime.MarketChatRealtime.MessagesRead;
import com.mypetlog.mypetlogapi.chat.realtime.MarketChatRealtime.Recipient;
import com.mypetlog.mypetlogapi.repository.chatRepository.ChatMessageAPIRepository;
import com.mypetlog.mypetlogapi.repository.chatRepository.ChatParticipantAPIRepository;
import com.mypetlog.mypetlogapi.repository.chatRepository.ChatRoomAPIRepository;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 중고거래 1:1 채팅. 방은 (상품, 구매자)마다 하나이며 roomCode가 그 자연키다.
 * 스키마 변경 없이 기존 chat_rooms.room_code 유니크 제약으로 중복 생성을 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class MarketChatService {
    public static final String PURPOSE = "MARKET";
    public static final String ROLE_BUYER = "BUYER";
    public static final String ROLE_SELLER = "SELLER";
    static final int MAX_CONTENT = 1000;
    static final int MAX_PAGE_SIZE = 100;
    private static final Pattern ROOM_CODE = Pattern.compile("MKT-(\\d{1,18})-(\\d{1,18})");
    private static final Pattern CLIENT_ID = Pattern.compile("[A-Za-z0-9_-]{8,80}");

    @PersistenceContext
    private EntityManager entityManager;
    private final ChatRoomAPIRepository rooms;
    private final ChatParticipantAPIRepository participants;
    private final ChatMessageAPIRepository messages;
    private final MarketProductAPIRepository products;
    private final ApplicationEventPublisher events;

    static String roomCode(Long productId, Long buyerId) {
        return "MKT-" + productId + "-" + buyerId;
    }

    static Long productIdOf(String roomCode) {
        var matcher = ROOM_CODE.matcher(roomCode);
        return matcher.matches() ? Long.valueOf(matcher.group(1)) : null;
    }

    /** 구매자가 상품 판매자와의 방을 연다. 이미 있으면 기존 방을 돌려준다. */
    public RoomDTO openRoom(Long productId, Users buyer) {
        MarketProduct product = products.findForUpdate(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        entityManager.refresh(product);
        if (product.getSeller().getId().equals(buyer.getId())) throw new CustomException(ErrorCode.NO_PERMISSION);
        String code = roomCode(productId, buyer.getId());
        ChatRoom room = rooms.findByRoomCodeAndDeletedAtIsNull(code).orElse(null);
        if (room == null) {
            if (product.getStatus() == MarketProduct.Status.HIDDEN) throw new CustomException(ErrorCode.PRODUCT_NOT_FOUND);
            if (product.getStatus() == MarketProduct.Status.SOLD) throw new CustomException(ErrorCode.MARKET_STATE_CONFLICT);
            room = rooms.save(ChatRoom.builder().roomCode(code).purpose(PURPOSE).build());
            participants.save(ChatParticipant.builder().room(room).users(buyer).role(ROLE_BUYER).build());
            participants.save(ChatParticipant.builder().room(room).users(product.getSeller()).role(ROLE_SELLER).build());
            entityManager.flush();
        }
        return toRooms(List.of(room), buyer.getId()).getFirst();
    }

    @Transactional(readOnly = true)
    public PageResponse<RoomDTO> myRooms(Users user, Integer page, Integer size) {
        var pageable = pageRequest(page, size);
        long total = rooms.countForUser(user.getId(), PURPOSE);
        List<ChatRoom> found = total == 0 ? List.of()
                : rooms.findPageForUser(user.getId(), PURPOSE, pageable.getPageSize(), pageable.getOffset());
        return PaginationUtils.toPageResponse(toRooms(found, user.getId()), pageable, total, "채팅방 목록 조회 성공");
    }

    @Transactional(readOnly = true)
    public RoomDTO getRoom(String roomCode, Users user) {
        return toRooms(List.of(participantRoom(roomCode, user, false)), user.getId()).getFirst();
    }

    /**
     * before가 있으면 그보다 오래된 메시지를, after가 있으면 그 이후 메시지를 조회한다(재접속 보충용).
     * 둘 다 없으면 최신 메시지부터 조회한다.
     */
    @Transactional(readOnly = true)
    public MessageSlice messages(String roomCode, Users user, Long before, Long after, Integer size) {
        if (before != null && after != null) throw new CustomException(ErrorCode.INVALID_INPUT);
        if ((before != null && before < 1) || (after != null && after < 0)) throw new CustomException(ErrorCode.INVALID_INPUT);
        int limit = size == null ? 30 : size;
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new CustomException(ErrorCode.INVALID_INPUT);
        ChatRoom room = participantRoom(roomCode, user, false);
        var window = PageRequest.of(0, limit + 1);
        List<ChatMessage> found;
        if (after != null) {
            found = new ArrayList<>(messages.findByRoomIdAndIdGreaterThanAndDeletedAtIsNullOrderByIdAsc(room.getId(), after, window));
        } else {
            found = new ArrayList<>(messages.findByRoomIdAndIdLessThanAndDeletedAtIsNullOrderByIdDesc(
                    room.getId(), before == null ? Long.MAX_VALUE : before, window));
        }
        boolean hasMore = found.size() > limit;
        if (hasMore) found = new ArrayList<>(found.subList(0, limit));
        if (after == null) Collections.reverse(found);
        return new MessageSlice(found.stream().map(m -> toMessage(m, user.getId())).toList(), hasMore);
    }

    /** 같은 clientMessageId로 다시 보내면 새로 저장하지 않고 기존 메시지를 돌려준다. */
    public MessageDTO send(String roomCode, Users sender, SendMessageRequest request) {
        if (request == null || request.clientMessageId() == null || !CLIENT_ID.matcher(request.clientMessageId()).matches())
            throw new CustomException(ErrorCode.INVALID_INPUT);
        String content = request.content() == null ? "" : request.content().strip();
        if (content.isEmpty() || content.length() > MAX_CONTENT) throw new CustomException(ErrorCode.INVALID_INPUT);
        ChatRoom room = participantRoom(roomCode, sender, true);
        var existing = messages.findFirstByRoomIdAndSenderIdAndExternalMessageId(room.getId(), sender.getId(), request.clientMessageId());
        if (existing.isPresent()) return toMessage(existing.get(), sender.getId());
        ChatMessage saved = messages.save(ChatMessage.builder().room(room).sender(sender).type(ChatMessage.MessageType.TEXT)
                .content(content).externalMessageId(request.clientMessageId()).build());
        // 멱등 재전송은 위에서 반환되므로 새로 저장한 메시지만 커밋 후 실시간으로 알린다.
        events.publishEvent(new MessageSaved(room.getRoomCode(), toMessage(saved, null), recipients(room, saved)));
        return toMessage(saved, sender.getId());
    }

    /** 상대가 보낸 안 읽은 메시지를 모두 읽음 처리한다. */
    public ReadResult markRead(String roomCode, Users user) {
        ChatRoom room = participantRoom(roomCode, user, false);
        LocalDateTime now = LocalDateTime.now();
        int updated = messages.markReadByRecipient(room.getId(), user.getId(), now);
        if (updated > 0) {
            ChatMessage latest = messages.findLatestByRoomIds(List.of(room.getId())).stream().findFirst().orElse(null);
            events.publishEvent(new MessagesRead(room.getRoomCode(), user.getId(), updated, now, recipients(room, latest)));
        }
        return new ReadResult(updated);
    }

    /** STOMP 구독 권한 확인용. 로그인 이메일의 사용자가 마켓 방 참여자인지 본다. */
    @Transactional(readOnly = true)
    public boolean isParticipant(String roomCode, String email) {
        if (roomCode == null || email == null || roomCode.length() > 60) return false;
        return rooms.findByRoomCodeAndDeletedAtIsNull(roomCode)
                .filter(r -> PURPOSE.equals(r.getPurpose()))
                .map(r -> participants.findWithUsersByRoomIds(List.of(r.getId())).stream()
                        .anyMatch(p -> email.equals(p.getUsers().getEmail())))
                .orElse(false);
    }

    /** 참여자마다 채팅 목록 갱신에 쓸 마지막 메시지(받는 사람 기준 mine)와 안 읽은 수를 만든다. */
    private List<Recipient> recipients(ChatRoom room, ChatMessage latest) {
        List<Recipient> result = new ArrayList<>();
        for (ChatParticipant p : participants.findWithUsersByRoomIds(List.of(room.getId()))) {
            Users u = p.getUsers();
            long unread = messages.countUnreadByRoomIds(List.of(room.getId()), u.getId()).stream()
                    .mapToLong(row -> (Long) row[1]).sum();
            result.add(new Recipient(u.getEmail(), latest == null ? null : toMessage(latest, u.getId()), unread));
        }
        return result;
    }

    /** 참여자가 아니면 방의 존재 여부를 드러내지 않도록 404로 응답한다. */
    private ChatRoom participantRoom(String roomCode, Users user, boolean lock) {
        if (roomCode == null || roomCode.length() > 60) throw new CustomException(ErrorCode.CHAT_ROOM_NOT_FOUND);
        ChatRoom room = (lock ? rooms.findForUpdate(roomCode) : rooms.findByRoomCodeAndDeletedAtIsNull(roomCode))
                .filter(r -> PURPOSE.equals(r.getPurpose()))
                .orElseThrow(() -> new CustomException(ErrorCode.CHAT_ROOM_NOT_FOUND));
        if (!participants.existsByRoomIdAndUsersIdAndDeletedAtIsNull(room.getId(), user.getId()))
            throw new CustomException(ErrorCode.CHAT_ROOM_NOT_FOUND);
        return room;
    }

    private PageRequest pageRequest(Integer page, Integer size) {
        int p = page == null ? 1 : page;
        int s = size == null ? 20 : size;
        if (p < 1 || s < 1 || s > MAX_PAGE_SIZE) throw new CustomException(ErrorCode.INVALID_INPUT);
        return PageRequest.of(p - 1, s);
    }

    private List<RoomDTO> toRooms(List<ChatRoom> found, Long userId) {
        if (found.isEmpty()) return List.of();
        List<Long> ids = found.stream().map(ChatRoom::getId).toList();
        Map<Long, List<ChatParticipant>> members = participants.findWithUsersByRoomIds(ids).stream()
                .collect(Collectors.groupingBy(p -> p.getRoom().getId()));
        Map<Long, ChatMessage> latest = messages.findLatestByRoomIds(ids).stream()
                .collect(Collectors.toMap(m -> m.getRoom().getId(), Function.identity()));
        Map<Long, Long> unread = new HashMap<>();
        for (Object[] row : messages.countUnreadByRoomIds(ids, userId)) unread.put((Long) row[0], (Long) row[1]);
        Set<Long> productIds = found.stream().map(r -> productIdOf(r.getRoomCode())).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, MarketProduct> productMap = products.findAllById(productIds).stream()
                .collect(Collectors.toMap(MarketProduct::getId, Function.identity()));
        return found.stream().map(room -> {
            List<ChatParticipant> people = members.getOrDefault(room.getId(), List.of());
            String myRole = people.stream().filter(p -> p.getUsers().getId().equals(userId))
                    .map(ChatParticipant::getRole).findFirst().orElse(null);
            Counterpart other = people.stream().filter(p -> !p.getUsers().getId().equals(userId)).findFirst()
                    .map(p -> new Counterpart(p.getUsers().getId(), p.getUsers().getNickname(), p.getRole())).orElse(null);
            Long productId = productIdOf(room.getRoomCode());
            MarketProduct product = productId == null ? null : productMap.get(productId);
            ProductSummary summary = product == null ? null
                    : new ProductSummary(product.getId(), product.getTitle(), product.getStatus().name(), product.getThumbnailUrl());
            ChatMessage last = latest.get(room.getId());
            return new RoomDTO(room.getRoomCode(), summary, other, myRole, last == null ? null : toMessage(last, userId),
                    unread.getOrDefault(room.getId(), 0L), room.getCreatedAt());
        }).toList();
    }

    private MessageDTO toMessage(ChatMessage m, Long userId) {
        Users sender = m.getSender();
        return new MessageDTO(m.getId(), m.getExternalMessageId(), sender == null ? null : sender.getId(),
                sender == null ? null : sender.getNickname(), sender != null && userId != null && sender.getId().equals(userId),
                m.getType().name(), m.getContent(), m.getCreatedAt(), m.getReadAt());
    }
}
