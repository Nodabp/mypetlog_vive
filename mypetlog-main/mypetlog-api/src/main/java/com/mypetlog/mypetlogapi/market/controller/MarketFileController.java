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

    @Operation(summary = "상품 파일 조회", description = "상품에 등록된 파일 목록을 조회합니다.")
    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<List<FileUpload>>> getFilesByProduct(@PathVariable Long productId) {
        List<FileUpload> files = marketFileService.getFilesByProductId(productId);
        return ResponseEntity.ok(ApiResponse.success(files));
    }

    @Operation(summary = "상품 파일 삭제", description = "상품에 등록된 파일을 모두 삭제합니다.")
    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<Void>> deleteFilesByProduct(@PathVariable Long productId) {
        marketFileService.deleteFilesByProductId(productId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
