package com.mypetlog.mypetlogapi.file;

import com.mypetlog.common.core.other.*;
import com.mypetlog.common.core.util.*;
import com.mypetlog.mypetlogapi.file.support.LocalFtpServer;
import com.mypetlog.mypetlogapi.repository.systemRepository.FileUploadRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="MYPETLOG_RUN_AUTH_TESTS", matches="true")
@SpringBootTest(properties={"spring.jpa.hibernate.ddl-auto=validate", "com.mypetlog.ftp.recovery.poll-enabled=false"})
class LocalFtpRecoveryIntegrationTest {
    static final LocalFtpServer ftp;
    static {
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(System.getenv("SPRING_DATASOURCE_URL")))
            throw new IllegalStateException("Dedicated DB required");
        try { ftp = new LocalFtpServer(Files.createTempDirectory("mypetlog-ftp-recovery-")); }
        catch (Exception failure) { throw new ExceptionInInitializerError(failure); }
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
    @Autowired FtpRecoveryQueue queue;
    @Autowired FtpFileUploader uploader;
    @Autowired FtpConfig config;
    @Autowired FileUploadRepository files;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    @MockitoBean org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;
    TransactionTemplate tx;
    long owner;
    @BeforeEach void setup() {
        tx=new TransactionTemplate(manager);owner=UUID.randomUUID().getMostSignificantBits()&Long.MAX_VALUE;
        ftp.rejectDelete=path->false;ftp.failStoreAt=-1;
    }
    @AfterAll static void stop() { ftp.close(); }
    long pending() {
        return tx.execute(s->((Number) em.createNativeQuery("select count(*) from ftp_recovery_tasks where endpoint_key=:key")
                .setParameter("key",queue.endpointKey()).getSingleResult()).longValue());
    }
    void due() {
        tx.executeWithoutResult(s->em.createNativeQuery("update ftp_recovery_tasks set next_attempt_at=:now where endpoint_key=:key")
                .setParameter("now",LocalDateTime.now().minusSeconds(1)).setParameter("key",queue.endpointKey()).executeUpdate());
    }
    @AfterEach void cleanup() throws Exception {
        config.setBaseDir(ftp.config().getBaseDir());ftp.rejectDelete=path->false;ftp.failStoreAt=-1;
        for(var file:files.findByTargetTypeAndTargetId("FTP_RECOVERY_IT",owner))uploader.deleteFile(file.getStoragePath());
        files.deleteAll(files.findByTargetTypeAndTargetId("FTP_RECOVERY_IT",owner));
        due();for(int i=0;i<100 && queue.recoverNext();i++) { }
        assertEquals(0,pending());assertEquals(0,ftp.fileCount());
    }
    String orphan() {
        String path=StoragePathGenerator.generate("FTP_RECOVERY_IT",owner,"orphan.png");
        tx.executeWithoutResult(s->{queue.arm(path);try {
            FtpUtils.uploadFile(config,path,new ByteArrayInputStream(new byte[]{1,2,3}));
            FtpUtils.uploadFile(config,StoragePathGenerator.withExtension(StoragePathGenerator.generateThumbnailPath(path),"jpg"),new ByteArrayInputStream(new byte[]{4}));
        } catch(Exception e) {throw new RuntimeException(e);}s.setRollbackOnly();});
        return path;
    }
    @Test void freshWorkerRecoversIntentAfterInterruptedTransactionWithoutCallbacks() throws Exception {
        orphan();assertEquals(1,pending());assertEquals(2,ftp.fileCount());due();
        var restarted=new FtpRecoveryQueue(em,config,manager,false);
        assertTrue(restarted.recoverNext());assertEquals(0,pending());assertEquals(0,ftp.fileCount());
        int connections=ftp.connections.get();assertFalse(restarted.recoverNext());assertEquals(connections,ftp.connections.get());
    }
    @Test void failedCompensationIsDurableAndBackoffRetainsPartialTransfer() throws Exception {
        ftp.failStoreAt=ftp.stores.get()+2;ftp.rejectDelete=path->true;
        assertThrows(RuntimeException.class,()->uploader.upload(FtpStorageIntegrationTest.image("failed.png"),"FTP_RECOVERY_IT",owner));
        assertTrue(files.findByTargetTypeAndTargetId("FTP_RECOVERY_IT",owner).isEmpty());assertEquals(1,pending());assertEquals(1,ftp.fileCount());due();
        assertTrue(queue.recoverNext());assertEquals(1,pending());assertEquals(1,ftp.fileCount());assertFalse(queue.recoverNext());
        var attempts=tx.execute(s->((Number)em.createNativeQuery("select attempts from ftp_recovery_tasks where endpoint_key=:key")
                .setParameter("key",queue.endpointKey()).getSingleResult()).intValue());assertEquals(1,attempts);
        ftp.rejectDelete=path->false;due();assertTrue(new FtpRecoveryQueue(em,config,manager,false).recoverNext());
        assertEquals(0,pending());assertEquals(0,ftp.fileCount());
    }
    @Test void committedUploadAtomicallyRetiresIntent() throws Exception {
        var result=uploader.upload(FtpStorageIntegrationTest.image("live.png"),"FTP_RECOVERY_IT",owner);
        assertEquals(0,pending());assertEquals(2,ftp.fileCount());
        assertNull(files.findByStoragePath(result.getFileName()).orElseThrow().getDeletedAt());
    }
    @Test void staleDeleteIntentNeverDeletesActiveMetadata() throws Exception {
        var result=uploader.upload(FtpStorageIntegrationTest.image("live.png"),"FTP_RECOVERY_IT",owner);
        tx.executeWithoutResult(s->{queue.arm(result.getFileName());s.setRollbackOnly();});due();
        int connections=ftp.connections.get();assertTrue(queue.recoverNext());
        assertEquals(connections,ftp.connections.get());assertEquals(2,ftp.fileCount());assertEquals(0,pending());
    }
    @Test void deletionRetryHandlesMissingOriginalAndKeepsIntentUntilThumbnailIsGone() throws Exception {
        String path=orphan();FtpUtils.deleteFile(config,path);ftp.rejectDelete=p->p.contains("thumb");due();
        assertTrue(queue.recoverNext());assertEquals(1,pending());assertEquals(1,ftp.fileCount());
        ftp.rejectDelete=p->false;due();assertTrue(queue.recoverNext());assertEquals(0,pending());assertEquals(0,ftp.fileCount());
    }
    @Test void changedEndpointDoesNotConsumeOldEndpointTasks() throws Exception {
        orphan();due();config.setBaseDir("/different-root");
        try {assertFalse(queue.recoverNext());assertEquals(2,ftp.fileCount());}
        finally {config.setBaseDir(ftp.config().getBaseDir());}
        assertEquals(1,pending());assertTrue(queue.recoverNext());assertEquals(0,ftp.fileCount());
    }
    @Test void concurrentWorkersClaimOnlyOneTask() throws Exception {
        orphan();due();var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        try {
            Callable<Boolean> work=()->{start.await();return new FtpRecoveryQueue(em,config,manager,false).recoverNext();};
            var a=pool.submit(work);var b=pool.submit(work);start.countDown();
            assertNotEquals(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
            assertEquals(0,pending());assertEquals(0,ftp.fileCount());
        } finally {pool.shutdownNow();assertTrue(pool.awaitTermination(30,TimeUnit.SECONDS));}
    }
    @Test void lockedInFlightTaskIsSkippedUntilTransactionReleasesIt() throws Exception {
        orphan();due();var pool=Executors.newSingleThreadExecutor();var locked=new CountDownLatch(1);var release=new CountDownLatch(1);
        try {
            var holding=pool.submit(()->tx.executeWithoutResult(s->{em.createNativeQuery("select id from ftp_recovery_tasks where endpoint_key=:key for update")
                    .setParameter("key",queue.endpointKey()).getResultList();locked.countDown();
                try {if(!release.await(15,TimeUnit.SECONDS))throw new IllegalStateException("Timed out");}
                catch(InterruptedException e){Thread.currentThread().interrupt();throw new RuntimeException(e);}}));
            assertTrue(locked.await(15,TimeUnit.SECONDS));assertFalse(queue.recoverNext());assertEquals(2,ftp.fileCount());
            release.countDown();holding.get(15,TimeUnit.SECONDS);assertTrue(queue.recoverNext());assertEquals(0,ftp.fileCount());
        } finally {release.countDown();pool.shutdownNow();assertTrue(pool.awaitTermination(30,TimeUnit.SECONDS));}
    }
    @Test void armRefusesMissingBusinessTransaction() { assertThrows(IllegalStateException.class,()->queue.arm("unused.png")); }
    @Test void hardHaltedChildJvmLeavesIntentForFreshWorker() throws Exception {
        String path=StoragePathGenerator.generate("FTP_RECOVERY_IT",owner,"crash.png");
        String id=tx.execute(s->{String task=queue.arm(path);s.setRollbackOnly();return task;});
        var classpath=new LinkedHashSet<String>();
        classpath.addAll(Arrays.asList(System.getProperty("java.class.path").split(java.io.File.pathSeparator)));
        for(ClassLoader loader=Thread.currentThread().getContextClassLoader();loader!=null;loader=loader.getParent()) {
            if(loader instanceof java.net.URLClassLoader urls)for(var url:urls.getURLs())
                if("file".equals(url.getProtocol()))classpath.add(java.nio.file.Path.of(url.toURI()).toString());
        }
        var arguments=Files.createTempFile("mypetlog-crash-probe-",".args");
        Files.writeString(arguments,"-cp\n\""+String.join(java.io.File.pathSeparator,classpath).replace('\\','/')+
                "\"\ncom.mypetlog.mypetlogapi.file.support.FtpRecoveryCrashProbe\n"+id+"\n");
        var builder=new ProcessBuilder(java.nio.file.Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),
                "@"+arguments.toString());
        builder.environment().put("RECOVERY_TEST_FTP_PORT",String.valueOf(config.getPort()));
        builder.environment().put("RECOVERY_TEST_FTP_USERNAME",config.getUsername());
        builder.environment().put("RECOVERY_TEST_FTP_PASSWORD",config.getPassword());
        builder.redirectErrorStream(true).redirectOutput(Files.createTempFile("mypetlog-crash-probe-",".log").toFile());
        var child=builder.start();
        try {
            assertTrue(child.waitFor(30,TimeUnit.SECONDS));assertEquals(37,child.exitValue());
            assertEquals(1,pending());assertEquals(1,ftp.fileCount());due();
            assertTrue(new FtpRecoveryQueue(em,config,manager,false).recoverNext());
            assertEquals(0,pending());assertEquals(0,ftp.fileCount());
        } finally {if(child.isAlive()){child.destroyForcibly();child.waitFor(10,TimeUnit.SECONDS);}}
    }
}
