package com.mypetlog.common.core.util;

import com.mypetlog.common.core.other.FtpConfig;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.net.ftp.*;
import java.io.*;
import java.time.Duration;
import java.util.*;

@Log4j2
public class FtpUtils {
    private static FTPClient connectAndLogin(FtpConfig config) throws IOException {
        FTPClient ftp=new FTPClient();
        ftp.setConnectTimeout(15_000);ftp.setControlEncoding("UTF-8");
        try {
            ftp.connect(config.getHost(),config.getPort());
            ftp.setSoTimeout(60_000);ftp.setDataTimeout(Duration.ofSeconds(60));ftp.setControlKeepAliveTimeout(Duration.ofSeconds(15));
            if(!FTPReply.isPositiveCompletion(ftp.getReplyCode())) throw new IOException("FTP connection rejected");
            if(!ftp.login(config.getUsername(),config.getPassword())) throw new IOException("FTP authentication rejected");
            try {ftp.sendCommand("OPTS UTF8 ON");} catch(IOException ignored) {}
            ftp.enterLocalPassiveMode();
            if(!ftp.setFileType(FTP.BINARY_FILE_TYPE)) throw new IOException("FTP binary mode rejected");
            return ftp;
        } catch(IOException | RuntimeException failure) {closeQuietly(ftp);throw failure;}
    }
    public static void uploadFile(FtpConfig config,String relativePath,InputStream input)throws IOException {
        if(input==null) throw new IOException("Missing upload stream");
        String full=fullPath(config,relativePath);
        FTPClient ftp=null;
        try {ftp=connectAndLogin(config);store(ftp,full,input);} finally {closeQuietly(ftp);}
    }
    public static void uploadFilesSequential(FtpConfig config,Map<String,InputStream> files)throws IOException {
        Map<String,InputStream> prepared=new LinkedHashMap<>();
        for(var entry:files.entrySet()) {
            if(entry.getValue()==null) throw new IOException("Missing upload stream");
            prepared.put(fullPath(config,entry.getKey()),entry.getValue());
        }
        FTPClient ftp=null;
        try {ftp=connectAndLogin(config);for(var entry:prepared.entrySet()) store(ftp,entry.getKey(),entry.getValue());}
        finally {closeQuietly(ftp);}
    }
    private static void store(FTPClient ftp,String full,InputStream input)throws IOException {
        int slash=full.lastIndexOf('/');String directory=full.substring(0,slash);String name=full.substring(slash+1);
        ensureDirectories(ftp,directory);
        if(!ftp.changeWorkingDirectory(directory.isEmpty()?"/":directory)) throw new IOException("FTP directory unavailable");
        if(!ftp.storeFile(name,input)) throw new IOException("FTP upload rejected ("+ftp.getReplyCode()+")");
        log.info("FTP upload OK: {}",full);
    }
    /** False means confirmed absent, never permission denied or an unverified failure. */
    public static boolean deleteFile(FtpConfig config,String relativePath)throws IOException {
        String full=fullPath(config,relativePath);FTPClient ftp=null;
        try {
            ftp=connectAndLogin(config);
            if(ftp.deleteFile(full)) return true;
            int failureCode=ftp.getReplyCode();
            if(confirmedAbsent(ftp,full)) return false;
            throw new IOException("FTP deletion not confirmed ("+failureCode+")");
        } finally {closeQuietly(ftp);}
    }
    private static boolean confirmedAbsent(FTPClient ftp,String path)throws IOException {
        String candidate=path;
        while(true) {
            int slash=candidate.lastIndexOf('/');String parent=slash==0?"/":candidate.substring(0,slash);String name=candidate.substring(slash+1);
            FTPFile[] entries=ftp.listFiles(parent);
            if(FTPReply.isPositiveCompletion(ftp.getReplyCode())) return Arrays.stream(entries).noneMatch(file->name.equals(file.getName()));
            if(parent.equals("/")) return false;
            candidate=parent;
        }
    }
    private static String fullPath(FtpConfig config,String relativePath)throws IOException {
        String path=normalizeRelativePath(relativePath);
        String base=config.getBaseDir()==null?"":config.getBaseDir().replace('\\','/').trim();
        if(base.chars().anyMatch(c->c<32 || c==127)) throw new IOException("Invalid FTP base directory");
        for(String segment:base.split("/")) if(segment.equals("..") || segment.equals(".")) throw new IOException("Invalid FTP base directory");
        base=base.replaceAll("/+","/").replaceAll("^/+|/+$","");
        return "/"+(base.isEmpty()?"":base+"/")+path;
    }
    private static String normalizeRelativePath(String relativePath)throws IOException {
        if(relativePath==null || relativePath.chars().anyMatch(c->c<32 || c==127)) throw new IOException("Invalid FTP path");
        String path=relativePath.replace('\\','/').trim().replaceAll("/+","/").replaceAll("^/+","");
        if(path.isEmpty() || path.endsWith("/")) throw new IOException("Missing FTP file name");
        for(String segment:path.split("/")) if(segment.equals("..") || segment.equals(".")) throw new IOException("FTP traversal rejected");
        return path;
    }
    private static void ensureDirectories(FTPClient ftp,String directory)throws IOException {
        StringBuilder current=new StringBuilder();
        for(String part:directory.split("/")) {
            if(part.isEmpty()) continue;current.append('/').append(part);
            if(!ftp.changeWorkingDirectory(current.toString())) {
                if(!ftp.makeDirectory(current.toString()) || !ftp.changeWorkingDirectory(current.toString())) throw new IOException("FTP directory creation rejected");
            }
        }
    }
    private static void closeQuietly(FTPClient ftp) {
        if(ftp==null) return;
        try {if(ftp.isConnected())ftp.logout();}catch(IOException ignored){}
        try {if(ftp.isConnected())ftp.disconnect();}catch(IOException ignored){}
    }
}
