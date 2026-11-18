package com.mypetlog.mypetlogapi.repository.boardRepository;

import com.mypetlog.entity.board.Board;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BoardAPIRepository extends JpaRepository<Board,Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Board b where b.id=:id")
    java.util.Optional<Board> findForUpdate(@Param("id") Long id);
    @Query("SELECT b FROM Board b WHERE b.createdAt >= :sevenDaysAgo ORDER BY (b.likeCount * 3 + b.viewCount + b.commentCount * 2) DESC")
    List<Board> findTopPopularBoards(@Param("sevenDaysAgo") LocalDateTime sevenDaysAgo, Pageable pageable);

    @Query("SELECT b FROM Board b WHERE (:petTypeId IS NOT NULL AND b.petType.id = :petTypeId) " +
            "OR (:petTypeId IS NULL AND :categoryId IS NOT NULL AND b.category.id = :categoryId)")
    Page<Board> findByPetTypeOrCategory(Long petTypeId, Long categoryId, Pageable pageable);

    Page<Board> findByAuthorId(Long userId, Pageable pageable);
}
