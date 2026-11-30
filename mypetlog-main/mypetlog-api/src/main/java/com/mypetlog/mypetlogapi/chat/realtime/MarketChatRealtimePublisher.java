package com.mypetlog.mypetlogapi.chat.realtime;

import com.mypetlog.mypetlogapi.chat.realtime.MarketChatRealtime.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 커밋된 채팅 변경만 STOMP로 내보낸다. 전송 실패는 REST 응답에 영향을 주지 않으며,
 * 클라이언트는 재연결 후 REST after 조회로 누락분을 보충한다.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class MarketChatRealtimePublisher {
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageSaved(MessageSaved event) {
        send(() -> messaging.convertAndSend(MarketChatRealtime.ROOM_TOPIC_PREFIX + event.roomCode(),
                new RoomMessageEvent(MarketChatRealtime.TYPE_MESSAGE, event.roomCode(), event.message())));
        notifyList(MarketChatRealtime.TYPE_MESSAGE, event.roomCode(), event.recipients());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessagesRead(MessagesRead event) {
        send(() -> messaging.convertAndSend(MarketChatRealtime.ROOM_TOPIC_PREFIX + event.roomCode(),
                new RoomReadEvent(MarketChatRealtime.TYPE_READ, event.roomCode(), event.readerId(), event.count(), event.readAt())));
        notifyList(MarketChatRealtime.TYPE_READ, event.roomCode(), event.recipients());
    }

    private void notifyList(String type, String roomCode, Iterable<Recipient> recipients) {
        for (Recipient r : recipients) {
            send(() -> messaging.convertAndSendToUser(r.email(), MarketChatRealtime.USER_QUEUE,
                    new ChatListEvent(type, roomCode, r.lastMessage(), r.unreadCount())));
        }
    }

    private void send(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            // 메시지는 이미 커밋됐다. 내용·수신자는 남기지 않는다.
            log.warn("Market chat realtime delivery failed: {}", e.getClass().getSimpleName());
        }
    }
}
