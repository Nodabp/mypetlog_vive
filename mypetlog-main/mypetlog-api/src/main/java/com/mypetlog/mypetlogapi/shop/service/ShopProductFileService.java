package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.common.core.util.StoragePathGenerator;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopProductImageAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import com.mypetlog.entity.shop.ShopProduct;
import com.mypetlog.entity.shop.ShopProductImage;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Log4j2
public class ShopProductFileService {

    private final ShopProductAPIRepository shopProductAPIRepository;
    private final ShopProductImageAPIRepository shopProductImageAPIRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader ftpFileUploader;
    private final FtpConfig ftpConfig;

    @Transactional
    public ShopProductDTO uploadProductImage(Long productId, MultipartFile file) {
        // 1. 상품 조회
        ShopProduct product = shopProductAPIRepository.findById(productId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        ShopProductDTO productDTO = new ShopProductDTO();

        try {
            // 2. FTP 업로드
            UploadResult result = ftpFileUploader.upload(file, "SHOP_PRODUCT", productId);

            // 3. ShopProductImage 엔티티 생성 및 저장
            ShopProductImage productImage = ShopProductImage.builder()
                    .product(product)
                    .imageUrl(result.getFileName()) // 원본 이미지 경로
                    .isMain(false) // 새로 업로드된 이미지는 기본적으로 대표 이미지 아님
                    .build();
            shopProductImageAPIRepository.save(productImage);

            // 4. 썸네일 URL 생성
            String thumbUrl = StoragePathGenerator.generateThumbnailPath(result.getPublicUrl());

            // 5. 상품 엔티티에 썸네일 URL 반영
            product.setThumbnailUrl(thumbUrl);
            shopProductAPIRepository.save(product); // DB 업데이트

            // 6. DTO 세팅
            productDTO.setId(product.getId());
            productDTO.setName(product.getName());
            productDTO.setDescription(product.getDescription());
            productDTO.setPrice(product.getPrice().getAmount());
            productDTO.setStock(product.getStock());
            productDTO.setActive(product.getActive());
            if (product.getCategory() != null) {
                productDTO.setCategoryId(product.getCategory().getId());
                productDTO.setCategoryName(product.getCategory().getName());
            }

            // 7. 이미지 URL 리스트 DTO 세팅
            List<String> imageUrls = new ArrayList<>();
            imageUrls.add(result.getPublicUrl()); // 원본 URL
            imageUrls.add(thumbUrl); // 썸네일 URL
            productDTO.setImageUrls(imageUrls);
            productDTO.setThumbnailUrl(thumbUrl); // 대표 썸네일 DTO 반영

        } catch (Exception e) {
            log.error("상품 이미지 업로드 실패: {}", file.getOriginalFilename(), e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }

        return productDTO;
    }


    @Transactional
    public void deleteProductImage(Long productId, String storagePath) {
        if (productId == null || storagePath == null) {
            log.warn("상품 이미지 삭제 요청 실패: productId 또는 storagePath가 null입니다.");
            return;
        }

        try {
            // FTP 원본 삭제
            boolean deleted = FtpUtils.deleteFile(ftpConfig, storagePath);
            if (deleted) log.info("원본 파일 삭제 성공: {}", storagePath);
            else log.warn("원본 파일 삭제 실패: {}", storagePath);

            // 썸네일 삭제
            String thumbPath = StoragePathGenerator.generateThumbnailPath(storagePath);
            boolean thumbDeleted = FtpUtils.deleteFile(ftpConfig, thumbPath);
            if (thumbDeleted) log.info("썸네일 삭제 성공: {}", thumbPath);
            else log.warn("썸네일 삭제 실패: {}", thumbPath);

            // 삭제할 이미지 엔티티 조회
            ShopProductImage imageToDelete = shopProductImageAPIRepository.findByProductIdAndImageUrl(productId, storagePath)
                    .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

            boolean wasMain = imageToDelete.getIsMain() != null && imageToDelete.getIsMain();
            // 삭제 대상이 대표 이미지인지 확인

            // DB에서 삭제
            shopProductImageAPIRepository.delete(imageToDelete);

            // 만약 삭제된 이미지가 대표 이미지였다면, 다른 이미지 중 첫 번째를 대표 이미지로 설정
            if (wasMain) {
                shopProductImageAPIRepository.findFirstByProductId(productId).ifPresent(img -> {
                    img.setIsMain(true);
                    shopProductImageAPIRepository.save(img);
                    log.info("대표 이미지 재설정: {}", img.getImageUrl());
                });
            }

        } catch (Exception e) {
            log.error("상품 이미지 삭제 중 오류 발생: {}", storagePath, e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
