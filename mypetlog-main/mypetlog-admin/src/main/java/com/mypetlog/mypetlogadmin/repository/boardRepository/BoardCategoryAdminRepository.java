package com.mypetlog.mypetlogadmin.repository.boardRepository;

import com.mypetlog.entity.board.BoardCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardCategoryAdminRepository extends JpaRepository<BoardCategory, Long> {
}
