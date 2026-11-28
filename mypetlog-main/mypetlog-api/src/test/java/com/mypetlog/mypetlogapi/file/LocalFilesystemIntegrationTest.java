package com.mypetlog.mypetlogapi.file;

import com.mypetlog.common.core.file.*;
import com.mypetlog.common.core.util.StoragePathGenerator;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS",matches="true")
@SpringBootTest(properties={"com.mypetlog.storage.driver=local","com.mypetlog.ftp.recovery.poll-enabled=false"})
class LocalFilesystemIntegrationTest {
    static final Path root;
    static { try { root=Files.createTempDirectory("filesystem-db-"); } catch(IOException e){throw new ExceptionInInitializerError(e);} }
    static final String namespace="test_"+UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void settings(DynamicPropertyRegistry registry) {
        registry.add("com.mypetlog.storage.root",()->root.toString());
        registry.add("com.mypetlog.storage.namespace",()->namespace);
        registry.add("com.mypetlog.storage.public-base",()->"http://localhost:8090/uploads");
    }
    @Autowired FtpFileUploader uploader;
    @Autowired FtpRecoveryQueue queue;
    @Autowired ObjectStorage storage;
    @Autowired ThumbnailConfig images;
    @Autowired FileUploadRepository repository;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    TransactionTemplate tx;
    long owner;
    @BeforeEach void setup(){tx=new TransactionTemplate(manager);owner=UUID.randomUUID().getMostSignificantBits()&Long.MAX_VALUE;}
    MockMultipartFile image()throws Exception {
        var bytes=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(48,48,BufferedImage.TYPE_INT_RGB),"png",bytes);
        return new MockMultipartFile("file","local.png","image/png",bytes.toByteArray());
    }
    void due(){tx.executeWithoutResult(s->em.createNativeQuery("update ftp_recovery_tasks set next_attempt_at='2000-01-01' where endpoint_key=:key").setParameter("key",queue.endpointKey()).executeUpdate());}
    long pending(){return tx.execute(s->((Number)em.createNativeQuery("select count(*) from ftp_recovery_tasks where endpoint_key=:key").setParameter("key",queue.endpointKey()).getSingleResult()).longValue());}
    @AfterEach void cleanup() throws Exception {
        tx.executeWithoutResult(s->{for(var file:repository.findByTargetTypeAndTargetId("STORAGE_IT",owner))repository.delete(file);
            em.createNativeQuery("delete from ftp_recovery_tasks where endpoint_key=:key").setParameter("key",queue.endpointKey()).executeUpdate();});
        try(var paths=Files.walk(root)){for(Path path:paths.filter(Files::isRegularFile).toList())Files.delete(path);}
    }
    @Test void realDiskAndDatabaseRoundtripWithoutFtp()throws Exception {
        var result=uploader.upload(image(),"STORAGE_IT",owner);
        assertTrue(Files.exists(root.resolve(result.getFileName())));
        assertTrue(Files.exists(root.resolve(StoragePathGenerator.withExtension(StoragePathGenerator.generateThumbnailPath(result.getFileName()),"jpg"))));
        assertEquals(storage.provider(),repository.findByStoragePath(result.getFileName()).orElseThrow().getStorageProvider());
        assertEquals(0,pending());assertTrue(uploader.deleteFile(result.getFileName()));
        assertFalse(Files.exists(root.resolve(result.getFileName())));
        assertNotNull(repository.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());
    }
    @Test void rollbackRemovesFilesAndWorkerClosesIntent()throws Exception {
        var photo=image();String[] path={null};
        tx.executeWithoutResult(s->{path[0]=uploader.upload(photo,"STORAGE_IT",owner).getFileName();s.setRollbackOnly();});
        assertFalse(Files.exists(root.resolve(path[0])));assertTrue(repository.findByStoragePath(path[0]).isEmpty());
        assertEquals(1,pending());due();assertTrue(queue.recoverNext());assertEquals(0,pending());
    }
    @Test void restartedWorkerRecoversInterruptedUpload()throws Exception {
        String path="storage_it/orphan.png";
        tx.executeWithoutResult(s->queue.arm(path));storage.put(path,new ByteArrayInputStream(new byte[]{1}));
        due();var restarted=new FtpRecoveryQueue(em,storage,manager,false);
        assertTrue(restarted.recoverNext());assertFalse(Files.exists(root.resolve(path)));assertEquals(0,pending());
    }
    @Test void recoveryDoesNotDeleteActiveFile()throws Exception {
        var result=uploader.upload(image(),"STORAGE_IT",owner);
        tx.executeWithoutResult(s->queue.arm(result.getFileName()));due();assertTrue(queue.recoverNext());
        assertTrue(Files.exists(root.resolve(result.getFileName())));assertEquals(0,pending());
    }
    @Test void thumbnailFailureRollsBackAndCanRecover()throws Exception {
        ObjectStorage failing=new ObjectStorage(){
            int writes;
            public String provider(){return storage.provider();}public String identity(){return storage.identity();}
            public String publicUrl(String key){return storage.publicUrl(key);}
            public void put(String key,InputStream input)throws IOException{if(++writes==2)throw new IOException("Synthetic thumbnail failure");storage.put(key,input);}
            public boolean delete(String key)throws IOException{return storage.delete(key);}
        };
        var guarded=new FtpFileUploader(failing,images,repository,queue);var photo=image();
        assertThrows(RuntimeException.class,()->tx.executeWithoutResult(s->guarded.upload(photo,"STORAGE_IT",owner)));
        assertTrue(repository.findByTargetTypeAndTargetId("STORAGE_IT",owner).isEmpty());
        try(var paths=Files.walk(root)){assertEquals(0,paths.filter(Files::isRegularFile).count());}
        due();assertTrue(queue.recoverNext());
    }
    @Test void mismatchedProviderDoesNotTouchBytes()throws Exception {
        var result=uploader.upload(image(),"STORAGE_IT",owner);
        tx.executeWithoutResult(s->{var file=repository.findByStoragePath(result.getFileName()).orElseThrow();file.setStorageProvider("FTP");repository.saveAndFlush(file);});
        assertThrows(RuntimeException.class,()->uploader.deleteFile(result.getFileName()));assertTrue(Files.exists(root.resolve(result.getFileName())));assertEquals(0,pending());
    }
    @Test void failedRecoveryRemainsPendingAndRetries()throws Exception {
        String path="storage_it/retry.png";tx.executeWithoutResult(s->queue.arm(path));storage.put(path,new ByteArrayInputStream(new byte[]{1}));
        ObjectStorage unavailable=new ObjectStorage(){
            public String provider(){return storage.provider();}public String identity(){return storage.identity();}
            public String publicUrl(String key){return storage.publicUrl(key);}
            public void put(String key,InputStream input)throws IOException{storage.put(key,input);}
            public boolean delete(String key)throws IOException{throw new IOException("Synthetic unavailable disk");}
        };
        due();assertTrue(new FtpRecoveryQueue(em,unavailable,manager,false).recoverNext());
        assertEquals(1,pending());assertTrue(Files.exists(root.resolve(path)));
        due();assertTrue(new FtpRecoveryQueue(em,storage,manager,false).recoverNext());assertEquals(0,pending());assertFalse(Files.exists(root.resolve(path)));
    }
    @Test void concurrentWorkersConsumeIntentOnce()throws Exception {
        String path="storage_it/concurrent.png";tx.executeWithoutResult(s->queue.arm(path));storage.put(path,new ByteArrayInputStream(new byte[]{1}));due();
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var start=new java.util.concurrent.CountDownLatch(1);
        try {
            java.util.concurrent.Callable<Boolean> work=()->{start.await();return new FtpRecoveryQueue(em,storage,manager,false).recoverNext();};
            var first=pool.submit(work);var second=pool.submit(work);start.countDown();
            int consumed=(first.get(10,java.util.concurrent.TimeUnit.SECONDS)?1:0)+(second.get(10,java.util.concurrent.TimeUnit.SECONDS)?1:0);
            assertEquals(1,consumed);assertEquals(0,pending());assertFalse(Files.exists(root.resolve(path)));
        } finally {pool.shutdownNow();}
    }
}
