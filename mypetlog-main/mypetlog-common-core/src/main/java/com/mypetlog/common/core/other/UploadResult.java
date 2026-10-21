package com.mypetlog.common.core.other;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "파일 업로드 결과")
public class UploadResult {

    @Schema(description = "저장 경로 (스토리지 내부 경로)", example = "board/2025/08/19/1234/uuid.jpg")
    private String fileName;

    @Schema(description = "원본 파일 이름", example = "dog.jpg")
    private String originalFileName;

    @Schema(description = "공개 URL", example = "http://sa98077.ipdisk.co.kr/publist/board/2025/08/19/1234/uuid.jpg")
    private String publicUrl;

    @Schema(description = "파일 크기 (bytes)", example = "204800")
    private long sizeBytes;

    @Schema(description = "MIME 타입", example = "image/jpeg")
    private String contentType;

    @Schema(description = "SHA-256 체크섬", example = "a3f5c81f9f8f...")
    private String checksum;
}