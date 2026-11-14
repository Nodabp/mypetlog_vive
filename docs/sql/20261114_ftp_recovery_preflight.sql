-- Read-only. Run against the explicitly selected target database using an approved connection.
SELECT DATABASE() AS selected_database, VERSION() AS server_version,
       @@read_only AS server_read_only, @@max_connections AS max_connections,
       @@session.time_zone AS session_time_zone, NOW(6) AS server_time,
       UTC_TIMESTAMP(6) AS server_utc_time;

SELECT table_name, engine, table_collation
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name IN ('file_uploads', 'ftp_recovery_tasks')
ORDER BY table_name;

SELECT table_name, column_name, column_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name IN ('file_uploads', 'ftp_recovery_tasks')
ORDER BY table_name, ordinal_position;

SELECT index_name, non_unique, seq_in_index, column_name, index_type
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'ftp_recovery_tasks'
ORDER BY index_name, seq_in_index;

SHOW GLOBAL STATUS WHERE Variable_name IN ('Threads_connected', 'Max_used_connections');
