package com.mypetlog.mypetlogapi.market.service;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import com.mypetlog.mypetlogapi.repository.marketRepository.MarketProductAPIRepository;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@Service @RequiredArgsConstructor
public class MarketFileService {
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    private com.mypetlog.entity.market.MarketProduct lockProduct(Long id) {
        var product=products.findForUpdate(id).orElseThrow(()->new CustomException(ErrorCode.PRODUCT_NOT_FOUND));
        entityManager.refresh(product,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        return product;
    }
    private final FileUploadRepository files;
    private final FtpFileUploader uploader;
    private final MarketProductAPIRepository products;
    public List<FileUpload> getFilesByProductId(Long productId) {
        List<FileUpload> result=new ArrayList<>(files.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PRODUCT",productId));
        result.addAll(files.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("MARKET_PRODUCT",productId));
        return result;
    }
    @Transactional
    public List<UploadResult> uploadFiles(Long productId,List<MultipartFile> incoming) {
        if(incoming==null || incoming.isEmpty() || incoming.size()>5 || incoming.stream().anyMatch(f->f==null || f.isEmpty()))
            throw new CustomException(ErrorCode.INVALID_INPUT);
        var product=lockProduct(productId);
        var results=uploader.uploadFiles(incoming,"MARKET_PRODUCT",productId);
        if(!results.isEmpty()) products.setThumbnailIfEmpty(product.getId(),results.get(0).getPublicUrl());
        return results;
    }
    @Transactional
    public void deleteFilesByProductId(Long productId) {
        var product=lockProduct(productId);
        for(var file:getFilesByProductId(productId)) uploader.deleteFile(file.getStoragePath());
        products.clearThumbnail(product.getId());
    }
}
