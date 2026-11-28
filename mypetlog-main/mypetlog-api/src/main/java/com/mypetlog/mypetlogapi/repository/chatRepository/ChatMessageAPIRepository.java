package com.mypetlog.mypetlogapi.repository.chatRepository;

import com.mypetlog.entity.chat.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatMessageAPIRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findByRoomIdAndIdLessThanAndDeletedAtIsNullOrderByIdDesc(Long roomId, Long beforeId, Pageable pageable);

    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findByRoomIdAndIdGreaterThanAndDeletedAtIsNullOrderByIdAsc(Long roomId, Long afterId, Pageable pageable);

    @EntityGraph(attributePaths = "sender")
    Optional<ChatMessage> findFirstByRoomIdAndSenderIdAndExternalMessageId(Long roomId, Long senderId, String externalMessageId);

    @EntityGraph(attributePaths = "sender")
    @Query("""
            select m from ChatMessage m where m.id in (
                select max(x.id) from ChatMessage x
                where x.room.id in :roomIds and x.deletedAt is null group by x.room.id)
            """)
    List<ChatMessage> findLatestByRoomIds(@Param("roomIds") Collection<Long> roomIds);

    /** 방별로 상대가 보낸 안 읽은 메시지 수. 결과 행은 [roomId, count]. */
    @Query("""
            select m.room.id, count(m) from ChatMessage m
            where m.room.id in :roomIds and m.deletedAt is null and m.readAt is null
              and m.sender is not null and m.sender.id <> :userId
            group by m.room.id
            """)
    List<Object[]> countUnreadByRoomIds(@Param("roomIds") Collection<Long> roomIds, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ChatMessage m set m.readAt = :now
            where m.room.id = :roomId and m.readAt is null and m.deletedAt is null
              and m.sender is not null and m.sender.id <> :userId
            """)
    int markReadByRecipient(@Param("roomId") Long roomId, @Param("userId") Long userId, @Param("now") LocalDateTime now);
}
