package com.mypetlog.common.core.util;

import com.mypetlog.common.core.api.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

public class PaginationUtils {

    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 10;

    /* 기본 페이징 생성 (page, size만 사용) 1부터 받도록 조정 중요!!!!! */
    public static Pageable createPageable(Integer page, Integer size) {
        int safePage = Optional.ofNullable(page).filter(p -> p > 0).orElse(1) - 1; // 1-based → 0-based
        int safeSize = Optional.ofNullable(size).filter(s -> s > 0).orElse(DEFAULT_SIZE);
        return PageRequest.of(safePage, safeSize);
    }

    /* 정렬 포함 페이징 생성 */
    public static Pageable createPageable(Integer page, Integer size, String sortBy, boolean isAsc) {
        Pageable base = createPageable(page, size);
        Sort sort = Sort.by(isAsc ? Sort.Direction.ASC : Sort.Direction.DESC, sortBy);
        return PageRequest.of(base.getPageNumber(), base.getPageSize(), sort);
    }

    /* Page → PageResponse 변환 */
    public static <T> PageResponse<T> toPageResponse(Page<T> pageData) {
        return new PageResponse<>(pageData);
    }

    /* Page → PageResponse 변환 + 커스텀 메시지 */
    public static <T> PageResponse<T> toPageResponse(Page<T> pageData, String message) {
        return new PageResponse<>(pageData, message);
    }

    public static <T> PageResponse<T> toPageResponse(List<T> content, Pageable pageable, long totalElements, String message) {
        /* Query Dsl 용 List를 받는 유틸 메서드*/
        return new PageResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), totalElements, message);
    }
}