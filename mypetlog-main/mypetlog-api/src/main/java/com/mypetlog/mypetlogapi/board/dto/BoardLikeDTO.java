package com.mypetlog.mypetlogapi.board.dto;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardLikeDTO {
    private Long id;
    private Long boardId;
    private Long userId;
}
