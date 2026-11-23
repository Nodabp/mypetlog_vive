package com.mypetlog.mypetlogadmin.global.file;

import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Getter
@Setter
public class FileUploadMultipleDTO {

    private List<MultipartFile> files;
    private String targetType;
    private Long targetId;
}
