package com.mypetlog.common.core.api;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import org.springframework.data.domain.Page;

import java.util.List;

@Getter
public class PageResponse<T> {

    @Schema(description = "데이터 목록")
    private final List<T> content;

    @Schema(description = "현재 페이지 번호 (0부터 시작)", example = "0")
    private final int page;

    @Schema(description = "페이지 크기", example = "10")
    private final int size;

    @Schema(description = "전체 데이터 개수", example = "124")
    private final long totalElements;

    @Schema(description = "전체 페이지 수", example = "13")
    private final int totalPages;

    @Schema(description = "응답 메시지", example = "조회 성공")
    private final String message;

    @Schema(description = "페이지 블록 시작 번호", example = "1")
    private final int startPage;

    @Schema(description = "페이지 블록 끝 번호", example = "10")
    private final int endPage;

    @Schema(description = "이전 블록 존재 여부", example = "false")
    private final boolean hasPrev;

    @Schema(description = "다음 블록 존재 여부", example = "true")
    private final boolean hasNext;


    private static final int BLOCK_SIZE = 10; // 페이지네이션 블록 크기

    public PageResponse(Page<T> pageData) {
        this(pageData, null);
    }

    public PageResponse(Page<T> pageData, String message) {
        this.content = pageData.getContent();
        this.page = pageData.getNumber();
        this.size = pageData.getSize();
        this.totalElements = pageData.getTotalElements();
        this.totalPages = pageData.getTotalPages();
        this.message = message;

        // 블록 계산
        int currentBlock = (int) Math.ceil((double) (page + 1) / BLOCK_SIZE);
        this.startPage = (currentBlock - 1) * BLOCK_SIZE + 1;
        this.endPage = Math.min(currentBlock * BLOCK_SIZE, totalPages);
        this.hasPrev = startPage > 1;
        this.hasNext = endPage < totalPages;
    }
    public PageResponse(List<T> content, int page, int size, long totalElements, String message) {
        /* 리스트 기반으로 확장된 생성자*/
        this.content = content;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = (int) Math.ceil((double) totalElements / size);
        this.message = message;

        int currentBlock = (int) Math.ceil((double) (page + 1) / BLOCK_SIZE);
        this.startPage = (currentBlock - 1) * BLOCK_SIZE + 1;
        this.endPage = Math.min(currentBlock * BLOCK_SIZE, totalPages);
        this.hasPrev = startPage > 1;
        this.hasNext = endPage < totalPages;
    }
}