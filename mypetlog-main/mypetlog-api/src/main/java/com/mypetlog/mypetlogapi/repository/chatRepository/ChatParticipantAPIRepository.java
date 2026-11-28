package com.mypetlog.mypetlogapi.repository.chatRepository;

import com.mypetlog.entity.chat.ChatParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ChatParticipantAPIRepository extends JpaRepository<ChatParticipant, Long> {

    boolean existsByRoomIdAndUsersIdAndDeletedAtIsNull(Long roomId, Long userId);

    @Query("""
            select p from ChatParticipant p join fetch p.users
            where p.room.id in :roomIds and p.deletedAt is null
            """)
    List<ChatParticipant> findWithUsersByRoomIds(@Param("roomIds") Collection<Long> roomIds);
}
