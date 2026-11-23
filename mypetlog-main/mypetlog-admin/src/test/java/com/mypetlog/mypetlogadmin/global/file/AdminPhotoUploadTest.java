package com.mypetlog.mypetlogadmin.global.file;

import com.mypetlog.common.core.error.*;
import com.mypetlog.common.core.file.*;
import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminPhotoUploadTest {
    @Test void singleAndBatchRejectNonPhotosBeforeOpeningFtpEvenIfConfigured() {
        var config=new ThumbnailConfig();config.setAllowedExtensions(List.of("txt","pdf","svg","png"));
        config.setThumbnailWidth(32);config.setThumbnailHeight(32);config.normalize();
        var repository=mock(FileUploadRepository.class);
        var uploader=new FtpFileUploader(mock(FtpConfig.class),config,repository,mock(FtpRecoveryQueue.class));
        try(var ftp=mockStatic(FtpUtils.class)) {
            for(var file:List.of(new MockMultipartFile("file","doc.txt","text/plain",new byte[]{1}),
                    new MockMultipartFile("file","doc.pdf","image/png",new byte[]{1}),
                    new MockMultipartFile("file","vector.svg","image/svg+xml","<svg/>".getBytes()),
                    new MockMultipartFile("file","broken.png","text/plain",new byte[]{1,2}))) {
                assertEquals(ErrorCode.INVALID_FILE_TYPE,assertThrows(CustomException.class,()->uploader.upload(file,"BOARD",1L)).getErrorCode());
                assertEquals(ErrorCode.INVALID_FILE_TYPE,assertThrows(CustomException.class,()->uploader.uploadFiles(List.of(file),"BOARD",1L)).getErrorCode());
            }
            ftp.verifyNoInteractions();verifyNoInteractions(repository);
        }
    }
}
