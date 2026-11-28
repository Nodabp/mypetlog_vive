package com.mypetlog.mypetlogapi.chat.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class MarketChatDTO {
    private MarketChatDTO() {}

    public record SendMessageRequest(String clientMessageId, String content) {}

    public record ProductSummary(Long id, String title, String status, String thumbnailUrl) {}

    public record Counterpart(Long userId, String nickname, String role) {}

    public record RoomDTO(String roomCode, ProductSummary product, Counterpart counterpart, String myRole,
                          MessageDTO lastMessage, long unreadCount, LocalDateTime createdAt) {}

    public record MessageDTO(Long id, String clientMessageId, Long senderId, String senderNickname, boolean mine,
                             String type, String content, LocalDateTime createdAt, LocalDateTime readAt) {}

    /** messages는 항상 id 오름차순. hasMore는 같은 방향으로 더 조회할 메시지가 있는지 나타낸다. */
    public record MessageSlice(List<MessageDTO> messages, boolean hasMore) {}

    public record ReadResult(int updated) {}
}
