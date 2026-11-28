package com.mypetlog.mypetlogapi.repository.chatRepository;

import com.mypetlog.entity.chat.ChatRoom;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatRoomAPIRepository extends JpaRepository<ChatRoom, Long> {

    Optional<ChatRoom> findByRoomCodeAndDeletedAtIsNull(String roomCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChatRoom r where r.roomCode=:code and r.deletedAt is null")
    Optional<ChatRoom> findForUpdate(@Param("code") String roomCode);

    /** 사용자가 참여한 방을 마지막 활동(마지막 메시지, 없으면 방 생성) 시각 최신순으로 조회한다. */
    @Query(value = """
            select r.* from chat_rooms r
            join chat_participants p on p.room_id = r.id
            where p.user_id = :userId and p.deleted_at is null
              and r.purpose = :purpose and r.deleted_at is null
            order by coalesce((select max(m.created_at) from chat_messages m
                               where m.room_id = r.id and m.deleted_at is null), r.created_at) desc, r.id desc
            limit :limit offset :offset
            """, nativeQuery = true)
    List<ChatRoom> findPageForUser(@Param("userId") Long userId, @Param("purpose") String purpose,
                                   @Param("limit") int limit, @Param("offset") long offset);

    @Query("""
            select count(p) from ChatParticipant p
            where p.users.id = :userId and p.deletedAt is null
              and p.room.purpose = :purpose and p.room.deletedAt is null
            """)
    long countForUser(@Param("userId") Long userId, @Param("purpose") String purpose);
}
