package com.mypetlog.common.core.other;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "com.mypetlog.ftp")
@Getter
@Setter
public class FtpConfig {

    private String host;
    private int port;
    private String baseDir; // 기본주소
    private String publicBase; // url 서비스용

    private String username;
    private String password;

    public String buildPublicUrl(String storagePath) {
        return String.format(
                "%s/%s",
                StringUtils.stripEnd(publicBase, "/"),
                StringUtils.stripStart(storagePath, "/")
        );
    }
}
