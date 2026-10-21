package com.mypetlog.mypetlogadmin.repository.boardRepository;

import com.mypetlog.entity.board.BoardLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BoardLikeAdminRepository extends JpaRepository<BoardLike, Long> {
    Optional<BoardLike> findByBoardIdAndUsersId(Long boardId, Long userId);
    Long countByBoardId(Long boardId);
    boolean existsByBoardIdAndUsersId(Long boardId, Long userId);
}
