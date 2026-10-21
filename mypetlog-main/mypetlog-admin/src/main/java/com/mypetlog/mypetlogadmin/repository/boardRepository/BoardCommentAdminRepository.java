package com.mypetlog.mypetlogadmin.repository.boardRepository;

import com.mypetlog.entity.board.BoardComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BoardCommentAdminRepository extends JpaRepository<BoardComment, Long> {
    // 페이징 적용
    Page<BoardComment> findByBoardId(Long boardId, Pageable pageable);

    // 비페이징
    List<BoardComment> findByBoardId(Long boardId);

    @Modifying
    @Query("UPDATE Board b SET b.commentCount = b.commentCount + 1 WHERE b.id = :boardId")
    void incrementCommentCount(@Param("boardId") Long boardId);

    @Modifying
    @Query("UPDATE Board b SET b.commentCount = b.commentCount - 1 WHERE b.id = :boardId AND b.commentCount > 0")
    void decrementCommentCount(@Param("boardId") Long boardId);
}
