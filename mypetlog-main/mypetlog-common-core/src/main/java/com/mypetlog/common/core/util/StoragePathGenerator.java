package com.mypetlog.common.core.util;


import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.util.UUID;

public class StoragePathGenerator {

    /*
     param targetType 연관 엔터티 타입 (예: BOARD, PROFILE ...)
     param targetId   연관 엔터티 PK
     param originalFilename 원본 파일명
     return ex) board/2025/08/19/1234/uuid.jpg
     */

    public static String generate(String targetType, Long targetId, String originalFilename) {
        if (StringUtils.isBlank(targetType) || targetId == null) {
            throw new IllegalArgumentException("targetType과 targetId는 필수입니다.");
        }

        // 소문자 + 안전 문자열

        String safeType = targetType.trim().toLowerCase();
        String ext = extractExtension(originalFilename);
        LocalDate now = LocalDate.now();

        return String.format("%s/%04d/%02d/%02d/%d/%s.%s",
                safeType,
                now.getYear(),
                now.getMonthValue(),
                now.getDayOfMonth(),
                targetId,
                UUID.randomUUID(),
                ext
        );
    }

    /*
     썸네일 파일 저장 경로 생성
     원본 경로를 받아서 thumbs/ 하위로 변환
     ex) board/2025/08/19/1234/thumbs/uuid.jpg
     */
    public static String generateThumbnailPath(String originalPath) {
        // thumbs/ 하위에 같은 파일명 유지
        int idx = originalPath.lastIndexOf('/');
        String dir = (idx >= 0) ? originalPath.substring(0, idx) : "";
        String name = (idx >= 0) ? originalPath.substring(idx + 1) : originalPath;
        return (dir.isEmpty() ? "thumbs" : dir + "/thumbs") + "/" + name;
    }

    public static String withExtension(String path, String newExt) {
        int idx = path.lastIndexOf('.');
        String base = (idx >= 0 ? path.substring(0, idx) : path);
        return base + "." + newExt.toLowerCase();
    }



    private static String extractExtension(String filename) {
        if (StringUtils.isBlank(filename) || !filename.contains(".")) {
            return "dat";
        }
        return StringUtils.substringAfterLast(filename, ".").toLowerCase();
    }
}

