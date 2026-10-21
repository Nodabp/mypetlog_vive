package com.mypetlog.mypetlogapi.file;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Getter
@Setter
public class FileUploadMultipleDTO {

    @ArraySchema(
            schema = @Schema(type = "string", format = "binary", description = "업로드할 파일들")
    )
    private List<MultipartFile> files;

    @Schema(description = "타겟 타입", example = "board")
    private String targetType;

    @Schema(description = "타겟 ID", example = "1234")
    private Long targetId;
}
