package com.mypetlog.mypetlogapi.file;

import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.mypetlogapi.file.support.LocalFtpServer;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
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
class LocalFtpStorageIntegrationTest {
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
    @Autowired com.mypetlog.common.core.other.FtpRecoveryQueue recoveryQueue;
    @Autowired jakarta.persistence.EntityManager recoveryEntityManager;
    @Autowired com.mypetlog.mypetlogapi.member.service.UserProfileFileService userPhotos;
    @Autowired com.mypetlog.mypetlogapi.pet.service.PetProfileFileService petPhotos;
    @Autowired com.mypetlog.mypetlogapi.pet.service.PetService petService;
    @Autowired com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository users;
    @Autowired com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository pets;
    @MockitoBean org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;
    TransactionTemplate tx;
    Long id;
    @BeforeEach void setup(){tx=new TransactionTemplate(manager);id=UUID.randomUUID().getMostSignificantBits()&Long.MAX_VALUE;ftp.failStoreAt=-1;ftp.rejectDelete=path->false;}
    @AfterEach void cleanup()throws Exception {
        ftp.failStoreAt=-1;ftp.rejectDelete=path->false;config.setPublicBase(ftp.config().getPublicBase());
        for(var file:repository.findByTargetTypeAndTargetId("FTP_IT",id))uploader.deleteFile(file.getStoragePath());
        repository.deleteAll(repository.findByTargetTypeAndTargetId("FTP_IT",id));
        tx.executeWithoutResult(s->recoveryEntityManager.createNativeQuery("update ftp_recovery_tasks set next_attempt_at=:now where endpoint_key=:key")
                .setParameter("now",java.time.LocalDateTime.now().minusSeconds(1)).setParameter("key",recoveryQueue.endpointKey()).executeUpdate());
        for(int i=0;i<100 && recoveryQueue.recoverNext();i++) { }
        assertEquals(0,ftp.fileCount());
    }
    @AfterAll static void stop(){ftp.close();}
    void empty()throws Exception {assertTrue(repository.findByTargetTypeAndTargetId("FTP_IT",id).isEmpty());assertEquals(0,ftp.fileCount());}
    com.mypetlog.entity.user.Users profileUser() {
        return users.saveAndFlush(com.mypetlog.entity.user.Users.builder().email("photo-"+UUID.randomUUID()+"@example.invalid")
                .nickname("Synthetic photo user").enabled(true).locked(false).build());
    }
    @Test void concurrentUserPhotoReplacementKeepsOnlyOneActivePhoto()throws Exception {
        var user=profileUser();var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        var start=new java.util.concurrent.CountDownLatch(1);
        try {
            var first=pool.submit(()->{start.await();return userPhotos.uploadProfileImage(user.getId(),FtpStorageIntegrationTest.image("first.png"));});
            var second=pool.submit(()->{start.await();return userPhotos.uploadProfileImage(user.getId(),FtpStorageIntegrationTest.image("second.png"));});
            start.countDown();var urls=List.of(first.get(30,java.util.concurrent.TimeUnit.SECONDS),second.get(30,java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(urls.contains(users.findById(user.getId()).orElseThrow().getProfileImageUrl()));
            assertEquals(1,repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("USER_PROFILE",user.getId()).size());
            assertEquals(2,ftp.fileCount());
        } finally {
            pool.shutdownNow();assertTrue(pool.awaitTermination(30,java.util.concurrent.TimeUnit.SECONDS));
            ftp.failStoreAt=-1;ftp.rejectDelete=path->false;
            userPhotos.deleteProfileImage(user.getId());repository.deleteAll(repository.findByTargetTypeAndTargetId("USER_PROFILE",user.getId()));users.deleteById(user.getId());
        }
    }
    @Test void petReplacementFailurePreservesCommittedPhotoAndRetryCleansOldFiles()throws Exception {
        var user=profileUser();var pet=pets.saveAndFlush(com.mypetlog.entity.pet.Pet.builder().owner(user).name("Synthetic photo pet").build());
        try {
            var previous=petPhotos.uploadPetImage(pet.getId(),FtpStorageIntegrationTest.image("old.png"));
            ftp.failStoreAt=ftp.stores.get()+2;
            assertThrows(RuntimeException.class,()->petPhotos.uploadPetImage(pet.getId(),FtpStorageIntegrationTest.image("new.png")));
            assertEquals(previous,pets.findById(pet.getId()).orElseThrow().getPhotoUrl());assertEquals(2,ftp.fileCount());
            assertEquals(1,repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET",pet.getId()).size());
            var replacement=petPhotos.uploadPetImage(pet.getId(),FtpStorageIntegrationTest.image("retry.png"));
            assertNotEquals(previous,replacement);assertEquals(replacement,pets.findById(pet.getId()).orElseThrow().getPhotoUrl());
            assertEquals(2,ftp.fileCount());assertEquals(1,repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET",pet.getId()).size());
        } finally {
            ftp.failStoreAt=-1;ftp.rejectDelete=path->false;
            petPhotos.deletePetImage(pet.getId());repository.deleteAll(repository.findByTargetTypeAndTargetId("PET",pet.getId()));pets.deleteById(pet.getId());users.deleteById(user.getId());
        }
    }
    @Test void committedUploadAndDeletePersist()throws Exception {
        var result=uploader.upload(FtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);
        assertEquals(2,ftp.fileCount());assertEquals(1,repository.findByTargetTypeAndTargetId("FTP_IT",id).size());
        uploader.deleteFile(result.getFileName());assertEquals(0,ftp.fileCount());
        assertNotNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());
    }
    void cleanPetFixture(Long petId,Long userId) {
        ftp.rejectDelete=path->false;
        for(var file:repository.findByTargetTypeAndTargetId("PET",petId))uploader.deleteFile(file.getStoragePath());
        repository.deleteAll(repository.findByTargetTypeAndTargetId("PET",petId));
        if(pets.existsById(petId))pets.deleteById(petId);
        users.deleteById(userId);
    }
    @Test void deletingPetCleansPhotoAndActiveMetadata()throws Exception {
        var user=profileUser();var pet=pets.saveAndFlush(com.mypetlog.entity.pet.Pet.builder().owner(user).name("Synthetic delete pet").build());
        try {
            petPhotos.uploadPetImage(pet.getId(),FtpStorageIntegrationTest.image("pet.png"));
            petService.deletePet(pet.getId());
            assertFalse(pets.existsById(pet.getId()));assertEquals(0,ftp.fileCount());
            assertTrue(repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET",pet.getId()).isEmpty());
        } finally {cleanPetFixture(pet.getId(),user.getId());}
    }
    @Test void rejectedPhotoDeletionRollsBackPetDeletionAndCanRetry()throws Exception {
        var user=profileUser();var pet=pets.saveAndFlush(com.mypetlog.entity.pet.Pet.builder().owner(user).name("Synthetic retry pet").build());
        try {
            String photo=petPhotos.uploadPetImage(pet.getId(),FtpStorageIntegrationTest.image("pet.png"));
            ftp.rejectDelete=path->true;
            assertThrows(RuntimeException.class,()->petService.deletePet(pet.getId()));
            assertEquals(photo,pets.findById(pet.getId()).orElseThrow().getPhotoUrl());assertEquals(2,ftp.fileCount());
            assertEquals(1,repository.findByTargetTypeIgnoreCaseAndTargetIdAndDeletedAtIsNull("PET",pet.getId()).size());
            ftp.rejectDelete=path->false;petService.deletePet(pet.getId());
            assertFalse(pets.existsById(pet.getId()));assertEquals(0,ftp.fileCount());
        } finally {cleanPetFixture(pet.getId(),user.getId());}
    }
    @Test void outerRollbackCompensatesSuccessfulUpload()throws Exception {
        tx.executeWithoutResult(status->{try{uploader.upload(FtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);}catch(Exception failure){throw new RuntimeException(failure);}status.setRollbackOnly();});empty();
    }
    @Test void laterOuterFailureCompensatesSuccessfulUpload()throws Exception {
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status->{try{uploader.upload(FtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);}catch(Exception failure){throw new RuntimeException(failure);}throw new IllegalStateException("Synthetic outer failure");}));empty();
    }
    @Test void secondFileTransferFailureRollsBackFirstMetadata()throws Exception {
        ftp.failStoreAt=ftp.stores.get()+3;
        assertThrows(RuntimeException.class,()->uploader.uploadFiles(List.of(FtpStorageIntegrationTest.image("a.png"),FtpStorageIntegrationTest.image("b.png")),"FTP_IT",id));empty();
    }
    @Test void realDatabaseConstraintFailureCompensatesTransfer()throws Exception {
        config.setPublicBase("http://127.0.0.1/"+"x".repeat(300));
        assertThrows(RuntimeException.class,()->uploader.upload(FtpStorageIntegrationTest.image("a.png"),"FTP_IT",id));empty();
    }
    @Test void partialDeleteKeepsMetadataActiveAndRetrySucceeds()throws Exception {
        var result=uploader.upload(FtpStorageIntegrationTest.image("a.png"),"FTP_IT",id);
        ftp.rejectDelete=path->path.contains("thumb");
        assertThrows(RuntimeException.class,()->uploader.deleteFile(result.getFileName()));
        assertNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());assertEquals(1,ftp.fileCount());
        ftp.rejectDelete=path->false;uploader.deleteFile(result.getFileName());
        assertNotNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());assertEquals(0,ftp.fileCount());
    }
}
