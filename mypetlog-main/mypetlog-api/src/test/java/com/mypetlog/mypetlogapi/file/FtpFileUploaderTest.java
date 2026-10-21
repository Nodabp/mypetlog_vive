package com.mypetlog.mypetlogapi.file;

import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.other.UploadResult;
import com.mypetlog.common.core.util.FtpUtils;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.hibernate.validator.internal.util.Contracts.assertNotNull;

@Log4j2
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "MYPETLOG_RUN_EXTERNAL_TESTS", matches = "true")
class FtpFileUploaderTest {

    @Autowired
    private FtpFileUploader ftpFileUploader;

    @Autowired
    private FtpConfig ftpConfig;

    @Test
    void ftpUploadTest() {

    }

//    @Test
//    void upload_shouldUploadFileToNasFtpServer() throws Exception {
//        // given
//        String originalFileName = "test-dog.jpg";
//        byte[] content = "fake-image-content".getBytes(); // 실제 이미지로 바꿔도 됨
//        MockMultipartFile mockFile = new MockMultipartFile(
//                "file", originalFileName, "image/jpeg", content
//        );
//
//        // when
//        UploadResult result = ftpFileUploader.upload(mockFile, "BOARD", 1L);
//
//        // then
//        assertNotNull(result);
//        System.out.println("✅ NAS FTP 업로드 성공!");
//        System.out.println("📁 파일 경로: " + result.getFileName());
//        System.out.println("🌐 공개 URL: " + result.getPublicUrl());
//    }

    @Test
    void testUploadFile() throws Exception {
        // given
        FtpConfig config = ftpConfig;

        // 업로드할 경로 (상대경로)
        String relativePath = "test/2025/08/19/1/hello.txt";

        // 업로드할 파일 내용
        String content = "Hello FTP Upload Test!";
        ByteArrayInputStream inputStream =
                new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));

        // when
        FtpUtils.uploadFile(config, relativePath, inputStream);

        // then
        // 서버에 /HDD1/Prjsrv/test/2025/08/19/1/hello.txt 업로드 되었는지 확인 필요
        // 여기서는 단순히 예외 없이 수행되는지만 확인
        System.out.println("업로드 성공 → " + config.getBaseDir() + "/" + relativePath);
    }


}
