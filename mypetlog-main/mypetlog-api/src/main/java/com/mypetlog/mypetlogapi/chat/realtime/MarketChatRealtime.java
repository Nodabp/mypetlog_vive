package com.mypetlog.mypetlogapi.chat.realtime;

import com.mypetlog.mypetlogapi.chat.dto.MarketChatDTO.MessageDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 마켓 채팅 실시간 전송의 목적지 이름, 트랜잭션 내부 이벤트, 클라이언트로 나가는 페이로드.
 * 클라이언트 계약은 docs/MARKET_CHAT_REALTIME_2026-11-30.md에 정리한다.
 */
public final class MarketChatRealtime {
    private MarketChatRealtime() {}

    public static final String ENDPOINT = "/ws/chat";
    public static final String ROOM_TOPIC_PREFIX = "/topic/chat/market/";
    /** 클라이언트가 구독하는 경로. 서버는 convertAndSendToUser(email, USER_QUEUE)로 보낸다. */
    public static final String USER_QUEUE = "/queue/chat";
    public static final String USER_QUEUE_SUBSCRIPTION = "/user" + USER_QUEUE;

    public static final String TYPE_MESSAGE = "MESSAGE";
    public static final String TYPE_READ = "READ";

    /** 참여자별 채팅 목록 갱신 정보. email은 STOMP Principal 이름(로그인 이메일)이다. */
    public record Recipient(String email, MessageDTO lastMessage, long unreadCount) {}

    /** 새 메시지가 저장된 트랜잭션에서 발행한다. 커밋 후에만 전송된다. */
    public record MessageSaved(String roomCode, MessageDTO message, List<Recipient> recipients) {}

    /** 읽음 처리로 1건 이상 바뀐 트랜잭션에서 발행한다. */
    public record MessagesRead(String roomCode, Long readerId, int count, LocalDateTime readAt, List<Recipient> recipients) {}

    /** /topic/chat/market/{roomCode} 새 메시지. message.mine은 항상 false이므로 senderId로 판단한다. */
    public record RoomMessageEvent(String type, String roomCode, MessageDTO message) {}

    /** /topic/chat/market/{roomCode} 읽음. readerId가 count건을 readAt 시각에 읽었다. */
    public record RoomReadEvent(String type, String roomCode, Long readerId, int count, LocalDateTime readAt) {}

    /** /user/queue/chat 채팅 목록 갱신. lastMessage.mine은 받는 사람 기준이다. */
    public record ChatListEvent(String type, String roomCode, MessageDTO lastMessage, long unreadCount) {}
}
