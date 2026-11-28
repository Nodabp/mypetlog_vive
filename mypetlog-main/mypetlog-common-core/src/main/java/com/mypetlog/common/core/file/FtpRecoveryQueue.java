package com.mypetlog.common.core.file;

import com.mypetlog.common.core.util.FtpUtils;
import com.mypetlog.common.core.util.StoragePathGenerator;
import jakarta.persistence.EntityManager;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** MySQL write-ahead cleanup queue shared by API and admin. Never transfer before arm(). */
@Log4j2
@Service
public class FtpRecoveryQueue {
    private final EntityManager entityManager;
    private final ObjectStorage storage;
    private final TransactionTemplate independent;
    private final boolean polling;

    @org.springframework.beans.factory.annotation.Autowired
    public FtpRecoveryQueue(EntityManager entityManager, ObjectStorage storage, PlatformTransactionManager manager,
                            @Value("${com.mypetlog.ftp.recovery.poll-enabled:true}") boolean polling) {
        this.entityManager = entityManager;
        this.storage = storage;
        this.polling = polling;
        independent = new TransactionTemplate(manager);
        independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        independent.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public FtpRecoveryQueue(EntityManager entityManager,FtpConfig config,PlatformTransactionManager manager,boolean polling) {
        this(entityManager,new FtpObjectStorage(config),manager,polling);
    }

    /** Intent survives caller rollback. The caller then holds its row lock until commit/rollback. */
    public String arm(String path) {
        if (!TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("FTP writes require a transaction");
        String id = UUID.randomUUID().toString();
        independent.executeWithoutResult(status -> entityManager.createNativeQuery(
                "insert into ftp_recovery_tasks (id,endpoint_key,storage_path,attempts,next_attempt_at,created_at) " +
                "values (:id,:endpoint,:path,0,:due,:created)")
                .setParameter("id", id).setParameter("endpoint", endpointKey()).setParameter("path", path)
                .setParameter("due", LocalDateTime.now().plusSeconds(30)).setParameter("created", LocalDateTime.now())
                .executeUpdate());
        // If a stalled caller lost the race to a worker, fail BEFORE any FTP write.
        var locked = entityManager.createNativeQuery("select id from ftp_recovery_tasks where id=:id for update")
                .setParameter("id", id).getResultList();
        if (locked.isEmpty()) throw new IllegalStateException("Storage recovery intent already consumed");
        return id;
    }

    /** Atomic with metadata commit. On rollback the independent intent becomes visible again. */
    public void complete(String id) {
        entityManager.createNativeQuery("delete from ftp_recovery_tasks where id=:id")
                .setParameter("id", id).executeUpdate();
    }

    public String endpointKey() {
        String identity = storage.identity();
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    @Scheduled(initialDelayString = "${com.mypetlog.ftp.recovery.initial-delay-ms:60000}",
               fixedDelayString = "${com.mypetlog.ftp.recovery.poll-delay-ms:60000}")
    public void poll() {
        if (!polling) return;
        try { for (int i = 0; i < 10 && recoverNext(); i++) { /* bounded batch */ } }
        catch (RuntimeException failure) {
            log.error("Storage recovery scan failed ({}); pending intents retained", failure.getClass().getSimpleName());
        }
    }

    /** A DB row lock spans FTP I/O; competing instances skip it instead of duplicating work. */
    public boolean recoverNext() {
        return Boolean.TRUE.equals(independent.execute(status -> {
            var tasks = entityManager.createNativeQuery("select id,storage_path,attempts from ftp_recovery_tasks " +
                    "where endpoint_key=:endpoint and next_attempt_at<=:now " +
                    "order by next_attempt_at,id limit 1 for update skip locked")
                    .setParameter("endpoint", endpointKey()).setParameter("now", LocalDateTime.now()).getResultList();
            if (tasks.isEmpty()) return false;
            Object[] task = (Object[]) tasks.get(0);
            String id = (String) task[0], path = (String) task[1];
            int attempts = ((Number) task[2]).intValue();
            Number active = (Number) entityManager.createNativeQuery("select count(*) from file_uploads " +
                    "where storage_provider=:provider and storage_path=:path and deleted_at is null")
                    .setParameter("provider",storage.provider()).setParameter("path", path).getSingleResult();
            // A rolled-back delete still has a live owner: never finish deleting that file.
            if (active.longValue() > 0) { complete(id); return true; }
            try {
                storage.delete(path);
                storage.delete(StoragePathGenerator.withExtension(StoragePathGenerator.generateThumbnailPath(path), "jpg"));
                complete(id);
            } catch (java.io.IOException failure) {
                int next = attempts == Integer.MAX_VALUE ? attempts : attempts + 1;
                long delay = Math.min(3600L, 30L << Math.min(next - 1, 7));
                entityManager.createNativeQuery("update ftp_recovery_tasks set attempts=:attempts," +
                        "next_attempt_at=:due,last_error='STORAGE_DELETE_FAILED' where id=:id")
                        .setParameter("attempts", next).setParameter("due", LocalDateTime.now().plusSeconds(delay))
                        .setParameter("id", id).executeUpdate();
                log.warn("Storage recovery task {} failed at attempt {}; retry retained", id, next);
            }
            return true;
        }));
    }
}
