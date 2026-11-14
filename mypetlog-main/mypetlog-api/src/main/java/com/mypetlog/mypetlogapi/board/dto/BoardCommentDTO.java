package com.mypetlog.mypetlogapi.board.dto;

import lombok.*;

import java.time.LocalDateTime;
import jakarta.validation.constraints.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardCommentDTO {
    private Long id;
    @Positive
    private Long boardId;
    @Positive
    private Long authorId;
    @Positive
    private Long parentId; // 대댓글이면 parentId 존재
    @NotBlank @Size(max=4000)
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String authorNickname;
}
