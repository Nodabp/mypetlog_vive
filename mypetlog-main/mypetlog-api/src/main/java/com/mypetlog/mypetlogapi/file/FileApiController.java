package com.mypetlog.mypetlogapi.file;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.other.FileUploader;
import com.mypetlog.common.core.other.UploadResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;


@RestController
@RequiredArgsConstructor
@RequestMapping("/api/files")
public class FileApiController {

    private final FileUploader fileUploader;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "파일 업로드", description = "FTP로 파일을 업로드합니다.")
    public ResponseEntity<ApiResponse<UploadResult>> uploadFile(@ModelAttribute FileUploadDTO dto) {
        UploadResult result = fileUploader.upload(dto.getFile(), dto.getTargetType(), dto.getTargetId());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping(value = "/upload/multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "다중 파일 업로드", description = "FTP로 여러 개의 파일을 업로드합니다.")
    public ResponseEntity<ApiResponse<List<UploadResult>>> uploadFiles(@ModelAttribute FileUploadMultipleDTO dto) {
        /* 파일만 업로드 하면 규칙에 의해 업로드 */
        List<UploadResult> results = fileUploader.uploadFiles(dto.getFiles(), dto.getTargetType(), dto.getTargetId());
        return ResponseEntity.ok(ApiResponse.success(results));
    }
    @DeleteMapping(value = "/delete")
    @Operation(summary = "단일 파일 삭제", description = "FTP로 단일 파일을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@RequestParam String storagePath) {
        /* 경로만 넣으면 삭제 ok */
        fileUploader.deleteFile(storagePath);
        return ResponseEntity.ok(ApiResponse.success(null,"삭제 성공"));
    }

}
