package com.mypetlog.mypetlogadmin.global.file;

import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class FileUploadDTO {

    private MultipartFile file;
    private String targetType;
    private Long targetId;
}
