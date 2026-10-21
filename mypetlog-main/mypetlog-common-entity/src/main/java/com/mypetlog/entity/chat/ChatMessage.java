package com.mypetlog.entity.chat;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "chat_messages")
public class ChatMessage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private Users sender; // SYSTEM 메시지는 null 허용

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private MessageType type;

    @Column(length = 4000)
    private String content;

    @Column(length = 255)
    private String attachmentUrl;

    // 외부 WS(노드) 연동 식별자
    @Column(length = 80)
    private String externalMessageId;

    @Column
    private LocalDateTime readAt; // 단순 읽음 타임스탬프(개별 수신자별 세분화 필요 시 별도 테이블 확장)

    public enum MessageType {TEXT, IMAGE, SYSTEM}
}
