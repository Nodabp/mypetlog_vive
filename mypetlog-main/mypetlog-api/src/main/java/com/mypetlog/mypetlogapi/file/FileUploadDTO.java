package com.mypetlog.mypetlogapi.file;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class FileUploadDTO {

    @Schema(description = "업로드할 파일", type = "string", format = "binary")
    private MultipartFile file;

    @Schema(description = "타겟 타입", example = "board")
    private String targetType;

    @Schema(description = "타겟 ID", example = "1234")
    private Long targetId;
}
