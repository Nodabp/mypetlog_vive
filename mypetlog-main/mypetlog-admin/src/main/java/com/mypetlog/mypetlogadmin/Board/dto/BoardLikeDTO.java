package com.mypetlog.mypetlogadmin.Board.dto;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardLikeDTO {

    private Long id;
    private Long boardId;
    private Long userId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
