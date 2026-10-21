package com.mypetlog.entity.help;


import com.mypetlog.entity.base.BaseEntity;
import com.mypetlog.entity.user.Users;
import lombok.*;
import jakarta.persistence.*;

@Entity
@Table(name = "help_replies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HelpReply extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private HelpTicket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Users author; // 관리자/상담원/사용자

    @Column(length = 4000, nullable = false)
    private String content;
}