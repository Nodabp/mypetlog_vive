package com.mypetlog.mypetlogapi.market.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.mypetlogapi.market.service.MarketFileService;
import com.mypetlog.entity.system.FileUpload;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/market/files")
@RequiredArgsConstructor
@Tag(name = "Market File API", description = "상품 파일 조회/삭제 API")
public class MarketFileController {

    private final MarketFileService marketFileService;
    private final com.mypetlog.mypetlogapi.market.security.MarketAccess access;

    @Operation(summary = "상품 파일 조회", description = "상품에 등록된 파일 목록을 조회합니다.")
    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<List<FileUpload>>> getFilesByProduct(@PathVariable Long productId, org.springframework.security.core.Authentication authentication) {
        access.visible(authentication,productId);
        List<FileUpload> files = marketFileService.getFilesByProductId(productId);
        return ResponseEntity.ok(ApiResponse.success(files));
    }

    @Operation(summary = "상품 파일 삭제", description = "상품에 등록된 파일을 모두 삭제합니다.")
    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<Void>> deleteFilesByProduct(@PathVariable Long productId, org.springframework.security.core.Authentication authentication) {
        access.requireSeller(authentication, productId);
        marketFileService.deleteFilesByProductId(productId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
    @PostMapping(value="/{productId}",consumes=org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<List<com.mypetlog.common.core.other.UploadResult>>> uploadFiles(
            @PathVariable Long productId, @RequestParam List<org.springframework.web.multipart.MultipartFile> files,
            org.springframework.security.core.Authentication authentication) {
        access.requireSeller(authentication,productId);
        if(files.isEmpty() || files.size()>5 || files.stream().anyMatch(org.springframework.web.multipart.MultipartFile::isEmpty))
            throw new com.mypetlog.common.core.error.CustomException(com.mypetlog.common.core.error.ErrorCode.INVALID_INPUT);
        return ResponseEntity.ok(ApiResponse.success(marketFileService.uploadFiles(productId,files)));
    }

}
