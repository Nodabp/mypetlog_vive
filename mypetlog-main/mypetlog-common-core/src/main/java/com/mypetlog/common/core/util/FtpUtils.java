package com.mypetlog.common.core.util;

import com.mypetlog.common.core.other.FtpConfig;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Map;

import static org.apache.commons.lang3.StringUtils.stripEnd;

@Log4j2
public class FtpUtils {

    private static FTPClient connectAndLogin(FtpConfig config) throws IOException {

        FTPClient ftp = getFtpClient(config); // 인텔리제이 자동 메서드 추출 기능 사용.

        if (!FTPReply.isPositiveCompletion(ftp.getReplyCode())) {
            String reply = ftp.getReplyString();
            closeQuietly(ftp);
            throw new IOException("FTP connect failed: " + reply);
        }

        if (!ftp.login(config.getUsername(), config.getPassword())) {
            String reply = ftp.getReplyString();
            closeQuietly(ftp);
            throw new IOException("FTP login failed: " + reply);
        }

        // UTF-8 협상 시도 (서버 지원 시)
        try { ftp.sendCommand("OPTS UTF8 ON"); } catch (Exception ignore) {}

        ftp.enterLocalPassiveMode();
        ftp.setFileType(FTP.BINARY_FILE_TYPE);
        return ftp;
    }

    @NotNull
    private static FTPClient getFtpClient(FtpConfig config) throws IOException {
        FTPClient ftp = new FTPClient();

        // 연결 전 설정 가능
        ftp.setConnectTimeout(15_000);
        ftp.setControlEncoding("UTF-8");

        ftp.connect(config.getHost(), config.getPort());

        // 연결 후 설정해야 하는 값들
        ftp.setSoTimeout(60_000);
//        ftp.setDataTimeout(60_000);
//        ftp.setControlKeepAliveTimeout(15); // 아래 최신 문법 , 대용량 처리 문제 때문에 duration 사용으로 변경 되었다고 함 이슈 확인.
        ftp.setDataTimeout(Duration.ofSeconds(60));           // 데이터 소켓 읽기 타임아웃
        ftp.setControlKeepAliveTimeout(Duration.ofSeconds(15)); // Control 채널 KeepAlive 주기
        return ftp;
    }

    public static void uploadFile(FtpConfig config, String relativePath, InputStream input) throws IOException {
        /* 단일 파일 업로드용 메서드 .*/
        FTPClient ftp = null;
        try {
            ftp = connectAndLogin(config);

            String baseDir = stripEnd(config.getBaseDir(), "/");
            String normalized = normalizeRelativePath(relativePath);
            String fullPath = (baseDir.isEmpty() ? "" : baseDir + "/") + normalized;

            int lastSlash = fullPath.lastIndexOf('/');
            if (lastSlash < 0) throw new IOException("Invalid full path computed: " + fullPath);

            String dirPath = fullPath.substring(0, lastSlash);
            String fileName = fullPath.substring(lastSlash + 1);
            if (fileName.isEmpty()) throw new IOException("File name is empty from: " + relativePath);

            ensureDirectories(ftp, dirPath);
            if (!ftp.changeWorkingDirectory(dirPath)) {
                throw new IOException("Failed to CWD to: " + dirPath + " - " + ftp.getReplyString());
            }

            boolean success = ftp.storeFile(fileName, input);
            if (!success) {
                int code = ftp.getReplyCode();
                String reply = ftp.getReplyString();
                throw new IOException("FTP upload failed (" + code + "): " + reply + " path=" + fullPath);
            }
            log.info("FTP upload OK → {}", fullPath);
        } finally {
            // InputStream은 호출자 소유: 여기서 닫지 않음.
            closeQuietly(ftp);
        }
    }

    public static void uploadFilesSequential(FtpConfig config, Map<String, InputStream> files) throws IOException {
        /* 다중 파일 업로드용 메서드 , 스레드 사용 때문에 다시. */
        FTPClient ftp = null;
        try {
            ftp = connectAndLogin(config);

            String baseDir = stripEnd(config.getBaseDir(), "/");

            for (Map.Entry<String, InputStream> entry : files.entrySet()) {
                String relativePath = entry.getKey();
                InputStream input = entry.getValue();

                String normalized = normalizeRelativePath(relativePath);
                String fullPath = (baseDir.isEmpty() ? "" : baseDir + "/") + normalized;

                int lastSlash = fullPath.lastIndexOf('/');
                if (lastSlash < 0) throw new IOException("Invalid full path computed: " + fullPath);

                String dirPath = fullPath.substring(0, lastSlash);
                String fileName = fullPath.substring(lastSlash + 1);
                if (fileName.isEmpty()) throw new IOException("File name is empty from: " + relativePath);

                ensureDirectories(ftp, dirPath);
                if (!ftp.changeWorkingDirectory(dirPath)) {
                    throw new IOException("Failed to CWD to: " + dirPath + " - " + ftp.getReplyString());
                }

                boolean success = ftp.storeFile(fileName, input);
                if (!success) {
                    int code = ftp.getReplyCode();
                    String reply = ftp.getReplyString();
                    throw new IOException("FTP upload failed (" + code + "): " + reply + " path=" + fullPath);
                }
                log.info("FTP upload OK → {}", fullPath);
            }
        } finally {
            /* 인풋 스트림은 호출자가 닫아줘야한다 !!!! */
            closeQuietly(ftp);
        }
    }

    public static boolean deleteFile(FtpConfig config, String remotePath) throws IOException {
        FTPClient ftp = null;
        String normalized = normalizeRelativePath(remotePath);
        String base = stripEnd(config.getBaseDir(), "/");
        String full = (base.isEmpty() ? "" : base + "/") + normalized;
        try {
            ftp = connectAndLogin(config);
            boolean ok = ftp.deleteFile(full);
            if (!ok) {
                int code = ftp.getReplyCode();
                String reply = ftp.getReplyString();
                log.warn("FTP delete failed: code={}, reply={}, path={}", code, reply, full);
            }
            return ok;
        } finally {
            closeQuietly(ftp);
        }
    }
    private static void closeQuietly(FTPClient ftp) {
        if (ftp == null) return;
        try { if (ftp.isConnected()) ftp.logout(); } catch (IOException ignore) {}
        try { if (ftp.isConnected()) ftp.disconnect(); } catch (IOException ignore) {}
    }

    // 디렉토리를 순차적으로 생성 + 이동
    private static void ensureDirectories(FTPClient ftpClient, String dirPath) throws IOException {
        String[] parts = dirPath.split("/");
        StringBuilder currentPath = new StringBuilder();

        for (String part : parts) {
            if (part.isEmpty()) continue;
            currentPath.append("/").append(part);

            if (!ftpClient.changeWorkingDirectory(currentPath.toString())) {
                // 디렉토리가 없으면 생성 후 이동
                if (!ftpClient.makeDirectory(currentPath.toString())) {
                    throw new IOException("FTP 디렉토리 생성 실패: " + currentPath);
                }
                ftpClient.changeWorkingDirectory(currentPath.toString());
            }
        }
    }

    private static String normalizeRelativePath(String relativePath) throws IOException {
        if (relativePath == null) throw new IOException("relativePath is null");
        // 통일된 구분자
        String p = relativePath.replace("\\", "/").trim();
        p = org.apache.commons.lang3.StringUtils.stripStart(p, "/");
        // 중복 슬래시 제거
        p = p.replaceAll("/+", "/");
        if (p.isEmpty()) throw new IOException("relativePath is empty");
        // 디렉터리 탈출 방지
        if (p.contains("..")) throw new IOException("Path traversal is not allowed: " + relativePath);
        return p;
    }
}
