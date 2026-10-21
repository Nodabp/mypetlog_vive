package com.mypetlog.mypetlogapi.board.dto;

import com.mypetlog.common.core.commonDTO.SearchRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Getter @Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoardSearchRequest extends SearchRequest {

    @Schema(description = "키워드")
    private String keyword;
    @Schema(description = "생성일 시작점")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startCreatedAt;
    @Schema(description = "생성일 종료점")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endCreatedAt;
    @Schema(description = "업데이트일 시작점")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startUpdatedAt;
    @Schema(description = "업데이트일 종료점")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endUpdatedAt;
    private Integer categoryId;
    private Integer petTypeId;
}
