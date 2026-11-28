package com.mypetlog.common.core.file;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter @Setter
@ConfigurationProperties(prefix="com.mypetlog.storage")
public class StorageProperties {
    private String driver="ftp";
    private String namespace;
    private String root;
    private String publicBase;
}
