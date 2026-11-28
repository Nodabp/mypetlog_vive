package com.mypetlog.common.core.file;

import com.mypetlog.common.core.util.FtpUtils;
import java.io.*;
import java.util.Locale;

/** Legacy adapter; new local development does not need FTP configuration. */
public record FtpObjectStorage(FtpConfig config) implements ObjectStorage {
    public String provider() { return "FTP"; }
    public String identity() {
        String base=config.getBaseDir().replace('\\','/').trim().replaceAll("/+","/").replaceAll("^/+|/+$","");
        return config.getHost().toLowerCase(Locale.ROOT)+"\n"+config.getPort()+"\n"+config.getUsername()+"\n"+base;
    }
    public String publicUrl(String key) { return config.buildPublicUrl(key); }
    public void put(String key, InputStream input) throws IOException { FtpUtils.uploadFile(config,key,input); }
    public boolean delete(String key) throws IOException { return FtpUtils.deleteFile(config,key); }
}
