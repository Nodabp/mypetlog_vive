package com.mypetlog.mypetlogadmin.global.file.support;

import com.mypetlog.common.core.file.FtpConfig;
import org.apache.ftpserver.*;
import org.apache.ftpserver.ftplet.*;
import org.apache.ftpserver.ftplet.DefaultFtpReply;
import org.apache.ftpserver.listener.ListenerFactory;
import org.apache.ftpserver.usermanager.PropertiesUserManagerFactory;
import org.apache.ftpserver.usermanager.impl.*;
import java.nio.file.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/** Real Apache FTP server. Control and passive data connections bind to loopback only. */
public final class LocalFtpServer implements AutoCloseable {
    public final Path home;
    public final AtomicInteger stores=new AtomicInteger();
    public final AtomicInteger connections=new AtomicInteger();
    public volatile int failStoreAt=-1;
    public volatile Predicate<String> rejectDelete=path->false;
    private final FtpServer server;
    private final int port;
    private final String password=UUID.randomUUID().toString();
    public LocalFtpServer(Path directory)throws Exception {
        home=Files.createDirectories(directory.resolve("home")).toAbsolutePath().normalize();
        try(var socket=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){port=socket.getLocalPort();}
        var factory=new FtpServerFactory();
        var listener=new ListenerFactory();listener.setServerAddress("127.0.0.1");listener.setPort(port);
        var data=new DataConnectionConfigurationFactory();data.setPassiveAddress("127.0.0.1");data.setPassiveExternalAddress("127.0.0.1");data.setPassivePorts("0");data.setActiveEnabled(false);
        listener.setDataConnectionConfiguration(data.createDataConnectionConfiguration());factory.addListener("default",listener.createListener());
        Files.createFile(directory.resolve("users.properties"));
        var users=new PropertiesUserManagerFactory();users.setFile(directory.resolve("users.properties").toFile());
        factory.setUserManager(users.createUserManager());
        var account=new BaseUser();account.setName("local_ftp_test");account.setPassword(password);account.setHomeDirectory(home.toString());account.setEnabled(true);account.setAuthorities(List.of(new WritePermission()));factory.getUserManager().save(account);
        factory.setFtplets(new HashMap<>(Map.of("faults",new DefaultFtplet(){
            @Override public FtpletResult onConnect(FtpSession session){connections.incrementAndGet();return FtpletResult.DEFAULT;}
            @Override public FtpletResult beforeCommand(FtpSession session,FtpRequest request)throws FtpException,IOException {
                if("STOR".equals(request.getCommand()) && stores.incrementAndGet()==failStoreAt){session.write(new DefaultFtpReply(450,"Synthetic write failure"));return FtpletResult.SKIP;}
                if("DELE".equals(request.getCommand()) && rejectDelete.test(request.getArgument())){session.write(new DefaultFtpReply(450,"Synthetic delete failure"));return FtpletResult.SKIP;}
                return FtpletResult.DEFAULT;
            }
        })));
        server=factory.createServer();server.start();
    }
    public FtpConfig config(){var config=new FtpConfig();config.setHost("127.0.0.1");config.setPort(port);config.setUsername("local_ftp_test");config.setPassword(password);config.setBaseDir("/uploads");config.setPublicBase("http://127.0.0.1:"+port+"/uploads");return config;}
    public Path original(String path){Path resolved=home.resolve("uploads").resolve(path).normalize();if(!resolved.startsWith(home))throw new IllegalArgumentException("Outside fixture");return resolved;}
    public long fileCount()throws IOException{try(var paths=Files.walk(home)){return paths.filter(Files::isRegularFile).count();}}
    @Override public void close(){server.stop();}
}
