package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.common.core.util.StoragePathGenerator;
import com.mypetlog.entity.shop.ShopReview;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopReviewAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopReviewDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.swing.text.html.Option;
import java.util.List;

@Service
@RequiredArgsConstructor
@Log4j2
public class ShopReviewFileService {

    private final ShopReviewAPIRepository shopReviewAPIRepository;
    private final FileUploadRepository fileUploadRepository;
    private final FtpFileUploader  ftpFileUploader;
    private final FtpConfig ftpConfig;

    @Transactional
    public ShopReviewDTO uploadReviewImage(Long reviewId, MultipartFile file) {
        ShopReview review = shopReviewAPIRepository.findById(reviewId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        ShopReviewDTO shopReviewDTO = new ShopReviewDTO();

        try {
            // 파일 업로드 수행
            UploadResult result = ftpFileUploader.upload(file, "SHOP_REVIEW", reviewId);

            // 리뷰에 이미지 경로 설정
            review.setImageUrl(result.getPublicUrl());

            ShopReview review1 = shopReviewAPIRepository.save(review);
            shopReviewDTO.setReviewId(review1.getId());
            shopReviewDTO.setImageUrl(review1.getImageUrl());;
            shopReviewDTO.setRating(review1.getRating());
            shopReviewDTO.setContent(review1.getContent());
            shopReviewDTO.setOrderItemId(review1.getOrderItem().getId());

        } catch (Exception e) {
            log.error("리뷰 이미지 업로드 실패: {}", file.getOriginalFilename(), e);
            throw new CustomException(ErrorCode.INTERNAL_ERROR);
        }

        return shopReviewDTO;
    }

    @Transactional
    public void deleteReviewImage(Long reviewId) {
        if (reviewId == null) {
            log.warn("리뷰 이미지 삭제 요청 실패: reviewId가 null입니다.");
            return;
        }
        ShopReview review = shopReviewAPIRepository.findById(reviewId)
                .orElseThrow(() -> new CustomException(ErrorCode.NOT_FOUND));

        List<FileUpload> files = fileUploadRepository.findByTargetTypeAndTargetId("SHOP_REVIEW", reviewId);

        if(files == null || files.isEmpty()) return;

        for (FileUpload file : files) {
            try {
                boolean deleted = FtpUtils.deleteFile(ftpConfig, file.getStoragePath());
                if (deleted) log.info("원본 파일 삭제 성공: {}", file.getStoragePath());
                else log.warn("원본 파일 삭제 실패: {}", file.getStoragePath());

                if (file.getContentType() != null && file.getContentType().startsWith("image/")) {
                    String thumbPath = StoragePathGenerator.withExtension(
                            StoragePathGenerator.generateThumbnailPath(file.getStoragePath()), "jpg");
                    boolean thumbDeleted = FtpUtils.deleteFile(ftpConfig, thumbPath);
                    if (thumbDeleted) log.info("썸네일 삭제 성공: {}", thumbPath);
                    else log.warn("썸네일 삭제 실패: {}", thumbPath);
                }

                fileUploadRepository.delete(file);

            } catch (Exception e) {
                log.error("리뷰 이미지 삭제 중 오류 발생: {}", file.getStoragePath(), e);
                throw new CustomException(ErrorCode.INTERNAL_ERROR);
            }
        }

        review.setImageUrl(null);
        shopReviewAPIRepository.save(review);
    }
}
