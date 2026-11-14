package com.mypetlog.mypetlogapi.board.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import jakarta.validation.constraints.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardDTO {
    private Long id;
    @Positive
    private Long categoryId;
    @Positive
    private Long authorId;
    private String authorNickname;
    @NotBlank @Size(max=150)
    private String title;
    @NotBlank @Size(max=8000)
    private String content;
    private Long viewCount;
    private Long likeCount;
    private Long commentCount;
    @Positive
    private Long petTypesId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

