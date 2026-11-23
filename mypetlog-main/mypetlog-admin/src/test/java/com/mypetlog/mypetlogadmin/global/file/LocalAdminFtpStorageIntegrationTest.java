package com.mypetlog.mypetlogadmin.global.file;

import com.mypetlog.common.core.file.FtpConfig;
import com.mypetlog.mypetlogadmin.global.file.support.LocalFtpServer;
import com.mypetlog.mypetlogadmin.repository.systemRepository.FileUploadRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real loopback FTP + dedicated MySQL; no production endpoints or business rows. */
@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties="spring.jpa.hibernate.ddl-auto=validate")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class LocalAdminFtpStorageIntegrationTest {
    static final LocalFtpServer ftp;
    static {
        if(!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))throw new IllegalStateException("Dedicated DB required");
        try {ftp=new LocalFtpServer(Files.createTempDirectory("mypetlog-ftp-db-"));}
        catch(Exception failure){throw new ExceptionInInitializerError(failure);}
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        var config=ftp.config();
        registry.add("com.mypetlog.ftp.host",config::getHost);
        registry.add("com.mypetlog.ftp.port",config::getPort);
        registry.add("com.mypetlog.ftp.username",config::getUsername);
        registry.add("com.mypetlog.ftp.password",config::getPassword);
        registry.add("com.mypetlog.ftp.base-dir",config::getBaseDir);
        registry.add("com.mypetlog.ftp.public-base",config::getPublicBase);
    }
    @Autowired FtpFileUploader uploader;
    @Autowired FileUploadRepository repository;
    @Autowired FtpConfig config;
    @Autowired PlatformTransactionManager manager;
    @Autowired com.mypetlog.common.core.file.FtpRecoveryQueue recoveryQueue;
    @Autowired com.mypetlog.mypetlogadmin.board.service.BoardService boards;
    @Autowired jakarta.persistence.EntityManager em;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    Long boardId, userId, categoryId;
    TransactionTemplate tx;
    Long id;
    @BeforeEach void setup(){tx=new TransactionTemplate(manager);id=UUID.randomUUID().getMostSignificantBits()&Long.MAX_VALUE;ftp.failStoreAt=-1;ftp.rejectDelete=path->false;}
    @AfterEach void cleanup()throws Exception {
        ftp.failStoreAt=-1;ftp.rejectDelete=path->false;config.setPublicBase(ftp.config().getPublicBase());
        for(var file:repository.findByTargetTypeAndTargetId("FTP_IT",id))uploader.deleteFile(file.getStoragePath());
        repository.deleteAll(repository.findByTargetTypeAndTargetId("FTP_IT",id));
        if (boardId != null) {
            for (var file : repository.findByTargetTypeAndTargetId("BOARD",boardId)) uploader.deleteFile(file.getStoragePath());
            repository.deleteAll(repository.findByTargetTypeAndTargetId("BOARD",boardId));
            db.update("DELETE FROM board_likes WHERE board_id=?",boardId);
            db.update("DELETE FROM boards WHERE id=?",boardId);
            db.update("DELETE FROM users WHERE id=?",userId);
            db.update("DELETE FROM board_categories WHERE id=?",categoryId);
        }
        tx.executeWithoutResult(s->em.createNativeQuery("update ftp_recovery_tasks set next_attempt_at=:now where endpoint_key=:key")
                .setParameter("now",java.time.LocalDateTime.now().minusSeconds(1)).setParameter("key",recoveryQueue.endpointKey()).executeUpdate());
        for(int i=0;i<100 && recoveryQueue.recoverNext();i++) { }
        assertEquals(0,ftp.fileCount());
    }
    @AfterAll static void stop(){ftp.close();}
    void empty()throws Exception {assertTrue(repository.findByTargetTypeAndTargetId("FTP_IT",id).isEmpty());assertEquals(0,ftp.fileCount());}
    String boardPhoto() throws Exception {
        tx.executeWithoutResult(status -> {
            var user=com.mypetlog.entity.user.Users.builder().email("admin-ftp-"+UUID.randomUUID()+"@example.invalid").nickname("Synthetic FTP user").enabled(true).locked(false).build();
            em.persist(user);userId=user.getId();
            var category=com.mypetlog.entity.board.BoardCategory.builder().name("Synthetic FTP category").build();
            em.persist(category);categoryId=category.getId();
            var board=com.mypetlog.entity.board.Board.builder().author(user).category(category).title("Synthetic FTP board").content("Synthetic").viewCount(0L).likeCount(0L).commentCount(0L).build();
            em.persist(board);em.flush();boardId=board.getId();
        });
        return uploader.upload(AdminFtpStorageIntegrationTest.image("board.png"),"BOARD",boardId).getFileName();
    }
    @Test void boardDeletionRemovesFilesAndCommitsMetadata() throws Exception {
        String path=boardPhoto();boards.deleteBoard(boardId);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM boards WHERE id=?",Integer.class,boardId));
        assertNotNull(repository.findByStoragePath(path).orElseThrow().getDeletedAt());assertEquals(0,ftp.fileCount());
    }
    @Test void rejectedFtpDeletionRollsBackBoardAndMetadataThenRetries() throws Exception {
        String path=boardPhoto();ftp.rejectDelete=ignored->true;
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/admin/board/"+boardId+"/delete")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("synthetic-ftp-admin").roles("ADMIN"))
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/admin/board/"+boardId))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists("errorMessage"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeCount(1));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM boards WHERE id=?",Integer.class,boardId));
        assertNull(repository.findByStoragePath(path).orElseThrow().getDeletedAt());assertEquals(2,ftp.fileCount());
        ftp.rejectDelete=ignored->false;boards.deleteBoard(boardId);assertEquals(0,ftp.fileCount());
    }
    @Test void linkedBoardRejectionPreservesAllPhotoBytes() throws Exception {
        String path=boardPhoto();
        tx.executeWithoutResult(status -> em.persist(com.mypetlog.entity.board.BoardLike.builder().board(em.getReference(com.mypetlog.entity.board.Board.class,boardId)).users(em.getReference(com.mypetlog.entity.user.Users.class,userId)).build()));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->boards.deleteBoard(boardId));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM boards WHERE id=?",Integer.class,boardId));
        assertNull(repository.findByStoragePath(path).orElseThrow().getDeletedAt());assertEquals(2,ftp.fileCount());
    }
    @Test void committedUploadAndDeletePersist()throws Exception {
        var result=uploader.upload(AdminFtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);
        assertEquals(2,ftp.fileCount());assertEquals(1,repository.findByTargetTypeAndTargetId("FTP_IT",id).size());
        uploader.deleteFile(result.getFileName());assertEquals(0,ftp.fileCount());
        assertNotNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());
    }
    @Test void outerRollbackCompensatesSuccessfulUpload()throws Exception {
        tx.executeWithoutResult(status->{try{uploader.upload(AdminFtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);}catch(Exception failure){throw new RuntimeException(failure);}status.setRollbackOnly();});empty();
    }
    @Test void laterOuterFailureCompensatesSuccessfulUpload()throws Exception {
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status->{try{uploader.upload(AdminFtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);}catch(Exception failure){throw new RuntimeException(failure);}throw new IllegalStateException("Synthetic outer failure");}));empty();
    }
    @Test void secondFileTransferFailureRollsBackFirstMetadata()throws Exception {
        ftp.failStoreAt=ftp.stores.get()+3;
        assertThrows(RuntimeException.class,()->uploader.uploadFiles(List.of(AdminFtpStorageIntegrationTest.image("a.png"),AdminFtpStorageIntegrationTest.image("b.png")),"FTP_IT",id));empty();
    }
    @Test void realDatabaseConstraintFailureCompensatesTransfer()throws Exception {
        config.setPublicBase("http://127.0.0.1/"+"x".repeat(300));
        assertThrows(RuntimeException.class,()->uploader.upload(AdminFtpStorageIntegrationTest.image("a.png"),"FTP_IT",id));empty();
    }
    @Test void partialDeleteKeepsMetadataActiveAndRetrySucceeds()throws Exception {
        var result=uploader.upload(AdminFtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);
        ftp.rejectDelete=path->path.contains("thumb");
        assertThrows(RuntimeException.class,()->uploader.deleteFile(result.getFileName()));
        assertNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());assertEquals(1,ftp.fileCount());
        ftp.rejectDelete=path->false;uploader.deleteFile(result.getFileName());
        assertNotNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());assertEquals(0,ftp.fileCount());
    }
}
