package com.mypetlog.mypetlogapi.repository.boardRepository;

import com.mypetlog.entity.board.BoardCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardCategoryAPIRepository extends JpaRepository<BoardCategory, Long> {
}
