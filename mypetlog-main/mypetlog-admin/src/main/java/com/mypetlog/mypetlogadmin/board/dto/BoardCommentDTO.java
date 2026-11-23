package com.mypetlog.mypetlogadmin.board.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardCommentDTO {
    private Long id;
    private Long boardId;
    private Long authorId;
    private Long parentId; // 대댓글이면 parentId 존재
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String authorNickname;
}
