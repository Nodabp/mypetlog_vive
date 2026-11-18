package com.mypetlog.entity.system;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Write-ahead cleanup intent; deliberately independent of business-row foreign keys. */
@Entity
@Table(name = "ftp_recovery_tasks", indexes = @Index(name = "idx_ftp_recovery_due", columnList = "endpoint_key,next_attempt_at"))
public class FtpRecoveryTask {
    @Id @Column(length = 36) private String id;
    @Column(nullable = false, length = 64) private String endpointKey;
    @Column(nullable = false, length = 255) private String storagePath;
    @Column(nullable = false) private int attempts;
    @Column(nullable = false) private LocalDateTime nextAttemptAt;
    @Column(nullable = false) private LocalDateTime createdAt;
    @Column(length = 40) private String lastError;
    protected FtpRecoveryTask() {}
}
