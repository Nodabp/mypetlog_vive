package com.mypetlog.entity.chat;

import com.mypetlog.entity.base.BaseEntity;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "chat_rooms",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_chat_rooms_code", columnNames = {"roomCode"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatRoom extends BaseEntity {

    @Column(length = 60, nullable = false)
    private String roomCode; // UUID 등

    @Column(length = 30, nullable = false)
    private String purpose;  // "SUPPORT","RESERVATION","DIRECT"
}
