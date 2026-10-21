package com.mypetlog.common.core.commonDTO;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Schema(description = "검색 및 페이징 요청 DTO")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SearchRequest {

    @Schema(description = "페이지 번호 (1부터 시작)", example = "1")
    private Integer page = 1;

    @Schema(description = "페이지 크기", example = "10")
    private Integer size = 10;

    @Schema(description = "정렬 기준 필드", example = "createdAt")
    private String sortBy = "createdAt";

    @Schema(description = "오름차순 여부", example = "false")
    private Boolean asc = false;
}
