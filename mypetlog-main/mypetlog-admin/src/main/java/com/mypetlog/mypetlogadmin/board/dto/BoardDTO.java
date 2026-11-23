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

public class BoardDTO {

    private Long id;
    private Long categoryId;
    private Long authorId;
    private String authorNickname;
    private String title;
    private String content;
    private Long viewCount;
    private Long likeCount;
    private Long commentCount;
    private Long petTypesId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

}
