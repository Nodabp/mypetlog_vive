package com.mypetlog.mypetlogapi.shop;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.entity.shop.*;
import com.mypetlog.mypetlogapi.file.FtpFileUploader;
import com.mypetlog.mypetlogapi.repository.shopRepository.*;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import com.mypetlog.mypetlogapi.shop.service.ShopProductFileService;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShopProductFileSafetyTest {
    final ShopProductAPIRepository products=mock(ShopProductAPIRepository.class);
    final ShopProductImageAPIRepository images=mock(ShopProductImageAPIRepository.class);
    final FileUploadRepository metadata=mock(FileUploadRepository.class);
    final FtpFileUploader uploader=mock(FtpFileUploader.class);
    final ShopProductFileService service=new ShopProductFileService(products,images,metadata,uploader,mock(FtpConfig.class));
    @Test void unregisteredPathNeverReachesStorage(){
        when(images.findByProductIdAndImageUrl(1L,"other-product/image.png")).thenReturn(Optional.empty());
        try(var ftp=mockStatic(FtpUtils.class)) {
            var error=assertThrows(CustomException.class,()->service.deleteProductImage(1L,"other-product/image.png"));
            assertEquals(ErrorCode.NOT_FOUND,error.getErrorCode());
            ftp.verifyNoInteractions();verifyNoInteractions(uploader);verify(images,never()).delete(any());
        }
    }
    @Test void invalidDeleteInputNeverReachesStorage(){
        try(var ftp=mockStatic(FtpUtils.class)) {
            for(Long id:new Long[]{null,0L,-1L})assertEquals(ErrorCode.INVALID_INPUT,assertThrows(CustomException.class,()->service.deleteProductImage(id,"synthetic.png")).getErrorCode());
            for(String path:new String[]{null," ","a".repeat(256)})assertEquals(ErrorCode.INVALID_INPUT,assertThrows(CustomException.class,()->service.deleteProductImage(1L,path)).getErrorCode());
            ftp.verifyNoInteractions();verifyNoInteractions(images,uploader);
        }
    }
    @Test void registeredPathUsesUploaderBeforeRemovingMetadata(){
        var image=ShopProductImage.builder().imageUrl("registered/image.png").isMain(false).build();
        when(images.findByProductIdAndImageUrl(1L,"registered/image.png")).thenReturn(Optional.of(image));
        when(uploader.deleteFile("registered/image.png")).thenReturn(true);
        service.deleteProductImage(1L,"registered/image.png");
        var order=inOrder(images,uploader);
        order.verify(images).findByProductIdAndImageUrl(1L,"registered/image.png");
        order.verify(uploader).deleteFile("registered/image.png");order.verify(images).delete(image);
    }
    @Test void storageFailurePreservesImageRecord(){
        var image=ShopProductImage.builder().imageUrl("registered/image.png").isMain(false).build();
        when(images.findByProductIdAndImageUrl(1L,"registered/image.png")).thenReturn(Optional.of(image));
        when(uploader.deleteFile("registered/image.png")).thenThrow(new CustomException(ErrorCode.INTERNAL_ERROR));
        assertThrows(CustomException.class,()->service.deleteProductImage(1L,"registered/image.png"));verify(images,never()).delete(any());
    }
    @Test void emptyUploadNeverReachesStorage(){
        assertEquals(ErrorCode.INVALID_INPUT,assertThrows(CustomException.class,()->service.uploadProductImage(1L,new MockMultipartFile("file",new byte[0]))).getErrorCode());
        verifyNoInteractions(uploader,products,images);
    }
    @Test void uploaderValidationStatusIsPreserved(){
        when(products.findById(1L)).thenReturn(Optional.of(new ShopProduct()));
        when(uploader.upload(any(),eq("SHOP_PRODUCT"),eq(1L))).thenThrow(new CustomException(ErrorCode.INVALID_FILE_TYPE));
        var error=assertThrows(CustomException.class,()->service.uploadProductImage(1L,new MockMultipartFile("file","test.exe","application/octet-stream",new byte[]{1})));
        assertEquals(ErrorCode.INVALID_FILE_TYPE,error.getErrorCode());verifyNoInteractions(images);
    }
    @Test void pngProductUsesTheActualJpegThumbnailUrl(){
        var product=new ShopProduct();product.setPrice(new com.mypetlog.entity.embed.Money(java.math.BigDecimal.valueOf(1000),"KRW"));
        when(products.findById(1L)).thenReturn(Optional.of(product));
        when(uploader.upload(any(),eq("SHOP_PRODUCT"),eq(1L))).thenReturn(com.mypetlog.common.core.other.UploadResult.builder()
                .fileName("shop_product/1/photo.png").publicUrl("http://127.0.0.1/uploads/shop_product/1/photo.png").build());
        var result=service.uploadProductImage(1L,new MockMultipartFile("file","photo.png","image/png",new byte[]{1}));
        assertEquals("http://127.0.0.1/uploads/shop_product/1/thumbs/photo.jpg",result.getThumbnailUrl());
        assertEquals(result.getThumbnailUrl(),product.getThumbnailUrl());
    }
}
