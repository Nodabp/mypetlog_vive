package com.mypetlog.mypetlogadmin.global.file;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.file.*;
import com.mypetlog.common.core.util.*;
import com.mypetlog.entity.system.FileUpload;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import com.mypetlog.mypetlogadmin.global.file.support.LocalFtpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.file.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminFtpStorageIntegrationTest {
    @TempDir Path root;
    LocalFtpServer ftp;
    FtpConfig config;
    FileUploadRepository repository;
    FtpFileUploader uploader;
    final Map<String,FileUpload> metadata=new HashMap<>();
    @BeforeEach void start()throws Exception {
        ftp=new LocalFtpServer(root);config=ftp.config();repository=mock(FileUploadRepository.class);
        when(repository.save(any())).thenAnswer(call->{FileUpload file=call.getArgument(0);metadata.put(file.getStoragePath(),file);return file;});
        when(repository.saveAndFlush(any())).thenAnswer(call->{FileUpload file=call.getArgument(0);metadata.put(file.getStoragePath(),file);return file;});
        when(repository.findByStoragePath(anyString())).thenAnswer(call->Optional.ofNullable(metadata.get(call.getArgument(0))));
        var images=new ThumbnailConfig();images.setAllowedExtensions(List.of("png","jpg","jpeg","txt"));images.setThumbnailWidth(32);images.setThumbnailHeight(32);images.setQuality(.85);images.setMaxSizeMb(1);images.normalize();
        uploader=new FtpFileUploader(config,images,repository,mock(FtpRecoveryQueue.class));
    }
    @AfterEach void stop(){if(ftp!=null)ftp.close();}
    @Test void queueWriteFailureStopsBeforeAnyFtpTransfer()throws Exception {
        var queue=mock(FtpRecoveryQueue.class);
        doThrow(new IllegalStateException("Synthetic queue persistence failure")).when(queue).arm(anyString());
        var images=new ThumbnailConfig();images.setAllowedExtensions(List.of("png"));images.setThumbnailWidth(32);images.setThumbnailHeight(32);images.normalize();
        var guarded=new FtpFileUploader(config,images,repository,queue);
        assertThrows(CustomException.class,()->guarded.upload(image("blocked.png"),"BOARD",10L));
        assertEquals(0,ftp.connections.get());assertEquals(0,ftp.fileCount());verifyNoInteractions(repository);
    }
    static byte[] png()throws IOException {var image=new BufferedImage(64,48,BufferedImage.TYPE_INT_RGB);var output=new ByteArrayOutputStream();ImageIO.write(image,"png",output);return output.toByteArray();}
    static MockMultipartFile image(String name)throws IOException{return new MockMultipartFile("files",name,"image/png",png());}
    Path thumb(String path){return ftp.original(StoragePathGenerator.withExtension(StoragePathGenerator.generateThumbnailPath(path),"jpg"));}
    @Test void realOriginalAndJpegThumbnailRoundtrip()throws Exception {
        var result=uploader.upload(image("한글 사진.png"),"MARKET_PRODUCT",10L);
        assertArrayEquals(png(),Files.readAllBytes(ftp.original(result.getFileName())));
        var thumbnail=ImageIO.read(thumb(result.getFileName()).toFile());assertEquals(32,thumbnail.getWidth());assertEquals(32,thumbnail.getHeight());
        assertEquals(2,ftp.fileCount());assertNotNull(metadata.get(result.getFileName()).getChecksum());
        assertTrue(uploader.deleteFile(result.getFileName()));assertEquals(0,ftp.fileCount());assertNotNull(metadata.get(result.getFileName()).getDeletedAt());
    }
    @Test void rootBaseDirectorySupportsRealTransfer()throws Exception {
        config.setBaseDir("/");FtpUtils.uploadFile(config,"nested/a.bin",new ByteArrayInputStream(new byte[]{1,2,3}));
        assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(ftp.home.resolve("nested/a.bin")));
    }
    @Test void thumbnailFailureCleansAlreadyTransferredOriginal()throws Exception {
        ftp.failStoreAt=2;assertThrows(CustomException.class,()->uploader.upload(image("a.png"),"MARKET_PRODUCT",11L));assertEquals(0,ftp.fileCount());
    }
    @Test void batchFailureCleansAllAttemptedFiles()throws Exception {
        ftp.failStoreAt=2;assertThrows(CustomException.class,()->uploader.uploadFiles(List.of(image("a.png"),image("b.png")),"MARKET_PRODUCT",12L));assertEquals(0,ftp.fileCount());
    }
    @Test void invalidBatchPreservesValidationErrorWithoutAnyTransfer()throws Exception {
        var error=assertThrows(CustomException.class,()->uploader.uploadFiles(List.of(image("ok.png"),image("bad.exe")),"MARKET_PRODUCT",13L));
        assertEquals(ErrorCode.INVALID_FILE_TYPE,error.getErrorCode());assertEquals(0,ftp.stores.get());assertEquals(0,ftp.fileCount());
    }
    @Test void corruptImageIsRejectedBeforeTransfer()throws Exception {
        var corrupt=new MockMultipartFile("file","bad.png","image/png",new byte[]{1,2});
        var error=assertThrows(CustomException.class,()->uploader.upload(corrupt,"MARKET_PRODUCT",14L));assertEquals(ErrorCode.INVALID_FILE_TYPE,error.getErrorCode());assertEquals(0,ftp.stores.get());assertEquals(0,ftp.fileCount());
    }
    @Test void databaseSaveFailureCleansPhysicalFiles()throws Exception {
        doThrow(new org.springframework.dao.DataIntegrityViolationException("Synthetic DB failure")).when(repository).save(any());
        doThrow(new org.springframework.dao.DataIntegrityViolationException("Synthetic DB failure")).when(repository).saveAndFlush(any());
        assertThrows(CustomException.class,()->uploader.upload(image("a.png"),"MARKET_PRODUCT",15L));assertEquals(0,ftp.fileCount());
    }
    @Test void deleteFailureKeepsMetadataActiveAndCanRetry()throws Exception {
        var result=uploader.upload(image("a.png"),"MARKET_PRODUCT",16L);ftp.rejectDelete=path->true;
        assertThrows(CustomException.class,()->uploader.deleteFile(result.getFileName()));assertNull(metadata.get(result.getFileName()).getDeletedAt());assertEquals(2,ftp.fileCount());
        ftp.rejectDelete=path->false;assertTrue(uploader.deleteFile(result.getFileName()));assertEquals(0,ftp.fileCount());
    }
    @Test void partialDeleteCanRetryWhenOriginalIsAlreadyGone()throws Exception {
        var result=uploader.upload(image("a.png"),"MARKET_PRODUCT",17L);ftp.rejectDelete=path->path.contains("/thumbs/");
        assertThrows(CustomException.class,()->uploader.deleteFile(result.getFileName()));assertNull(metadata.get(result.getFileName()).getDeletedAt());assertFalse(Files.exists(ftp.original(result.getFileName())));assertTrue(Files.exists(thumb(result.getFileName())));
        ftp.rejectDelete=path->false;assertTrue(uploader.deleteFile(result.getFileName()));assertEquals(0,ftp.fileCount());assertFalse(uploader.deleteFile(result.getFileName()));
    }
    @Test void traversalIsRejectedBeforeOpeningAConnection(){
        assertThrows(IOException.class,()->FtpUtils.uploadFile(config,"../escape.bin",new ByteArrayInputStream(new byte[]{1})));assertEquals(0,ftp.connections.get());
    }
    @Test void imageExtensionCannotBypassDecodeWithForgedMime()throws Exception {
        var result=uploader.upload(new MockMultipartFile("files","a.png","text/plain",png()),"MARKET_PRODUCT",18L);assertTrue(Files.exists(thumb(result.getFileName())));
    }
    @Test void validBatchWritesEveryOriginalAndThumbnail()throws Exception {
        var result=uploader.uploadFiles(List.of(image("a.png"),image("b.png")),"MARKET_PRODUCT",19L);assertEquals(2,result.size());assertEquals(4,ftp.fileCount());assertEquals(2,metadata.size());
    }
    @Test void configuredNonImageIsRejectedEvenWithImageBytesAndMime()throws Exception {
        for(var file:List.of(new MockMultipartFile("files","readme.txt","text/plain",new byte[]{1,2,3}),
                new MockMultipartFile("files","disguised.txt","image/png",png()))) {
            var error=assertThrows(CustomException.class,()->uploader.upload(file,"BOARD",20L));
            assertEquals(ErrorCode.INVALID_FILE_TYPE,error.getErrorCode());
        }
        assertEquals(0,ftp.connections.get());assertEquals(0,ftp.fileCount());verify(repository,never()).saveAndFlush(any());
    }
    @Test void legacyNonImageStillSupportsDeletion()throws Exception {
        FtpUtils.uploadFile(config,"BOARD/20/legacy.txt",new ByteArrayInputStream(new byte[]{1,2,3}));
        assertTrue(uploader.deleteFile("BOARD/20/legacy.txt"));assertEquals(0,ftp.fileCount());assertFalse(uploader.deleteFile("BOARD/20/legacy.txt"));
    }
    @Test void adminBoardDeletionCleansPhotoWithForgedMime()throws Exception {
        var result=uploader.upload(new MockMultipartFile("files","photo.png","text/plain",png()),"BOARD",30L);
        when(repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("BOARD",30L)).thenReturn(List.of(metadata.get(result.getFileName())));
        var service=new com.mypetlog.mypetlogadmin.board.service.BoardFileService(repository,uploader);
        service.deleteFilesByBoardId(30L);
        assertEquals(0,ftp.fileCount());
    }
}
