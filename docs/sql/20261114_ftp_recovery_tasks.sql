-- Add before deploying the FTP recovery queue. Run with a schema owner, not the app user.
-- No existing table or business data is modified. Review the target database first.
CREATE TABLE ftp_recovery_tasks (
    id varchar(36) NOT NULL,
    endpoint_key varchar(64) NOT NULL,
    storage_path varchar(255) NOT NULL,
    attempts int NOT NULL,
    next_attempt_at datetime(6) NOT NULL,
    created_at datetime(6) NOT NULL,
    last_error varchar(40) NULL,
    PRIMARY KEY (id),
    KEY idx_ftp_recovery_due (endpoint_key, next_attempt_at)
) ENGINE=InnoDB;
