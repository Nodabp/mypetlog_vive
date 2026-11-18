package com.mypetlog.mypetlogapi.file.support;

import com.mypetlog.common.core.other.FtpConfig;
import com.mypetlog.common.core.util.FtpUtils;
import java.io.ByteArrayInputStream;
import java.sql.DriverManager;

/** Disposable child JVM only: die after FTP transfer while holding the journal row lock. */
public class FtpRecoveryCrashProbe {
    public static void main(String[] args) throws Exception {
        String url=System.getenv("SPRING_DATASOURCE_URL");
        if (!"jdbc:mysql://127.0.0.1:13306/mypetlog_integration".equals(url)) throw new IllegalStateException("Dedicated DB required");
        var config=new FtpConfig();config.setHost("127.0.0.1");
        config.setPort(Integer.parseInt(System.getenv("RECOVERY_TEST_FTP_PORT")));
        config.setUsername(System.getenv("RECOVERY_TEST_FTP_USERNAME"));
        config.setPassword(System.getenv("RECOVERY_TEST_FTP_PASSWORD"));config.setBaseDir("/uploads");
        try(var connection=DriverManager.getConnection(url,System.getenv("SPRING_DATASOURCE_USERNAME"),System.getenv("SPRING_DATASOURCE_PASSWORD"))) {
            connection.setAutoCommit(false);
            try(var query=connection.prepareStatement("select storage_path from ftp_recovery_tasks where id=? for update")) {
                query.setString(1,args[0]);
                try(var rows=query.executeQuery()) {
                    if(!rows.next())throw new IllegalStateException("Missing recovery intent");
                    FtpUtils.uploadFile(config,rows.getString(1),new ByteArrayInputStream(new byte[]{7,8,9}));
                    Runtime.getRuntime().halt(37); // no finally, transaction completion or shutdown hook
                }
            }
        }
    }
}
