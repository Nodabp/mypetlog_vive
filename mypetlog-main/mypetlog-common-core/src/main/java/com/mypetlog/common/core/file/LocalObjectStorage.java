package com.mypetlog.common.core.file;

import java.io.*;
import java.net.URI;
import java.nio.file.*;

/** Persistent local implementation. The storage directory must be writable only by trusted processes. */
public final class LocalObjectStorage implements ObjectStorage {
    private final Path root;
    private final String namespace, publicBase;
    public LocalObjectStorage(StorageProperties properties) throws IOException {
        namespace=properties.getNamespace(); publicBase=properties.getPublicBase();
        if(namespace==null || !namespace.matches("[a-zA-Z0-9_-]{1,64}")) throw new IllegalArgumentException("Invalid storage namespace");
        URI uri=URI.create(publicBase);
        if(!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost()==null
                || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null) throw new IllegalArgumentException("Invalid storage public-base");
        Path configured=Path.of(properties.getRoot());
        if(!configured.isAbsolute()) throw new IllegalArgumentException("Storage root must be absolute");
        root=Files.createDirectories(configured).toRealPath();
    }
    public String provider(){return "LOCAL:"+namespace;}
    public String identity(){return "local:"+namespace;}
    public String publicUrl(String key){validate(key);return publicBase.replaceAll("/+$","")+"/"+key;}
    private void validate(String key){
        if(key==null || !key.matches("[A-Za-z0-9_/-]+\\.[A-Za-z0-9]+") || key.startsWith("/") || key.contains("//")
                || key.contains("../") || key.contains("/./")) throw new IllegalArgumentException("Invalid storage key");
    }
    private Path resolve(String key) throws IOException {
        validate(key); Path path=root.resolve(key).normalize();
        if(!path.startsWith(root)) throw new IOException("Outside storage root");
        Path cursor=root;
        for(Path segment:root.relativize(path)) {
            cursor=cursor.resolve(segment);
            if(Files.isSymbolicLink(cursor)) throw new IOException("Storage symbolic links are not allowed");
            if(Files.exists(cursor,LinkOption.NOFOLLOW_LINKS) && !cursor.toRealPath().startsWith(root)) throw new IOException("Outside storage root");
        }
        return path;
    }
    public void put(String key,InputStream input) throws IOException {
        Path target=resolve(key); Files.createDirectories(target.getParent()); resolve(key);
        Path temporary=target.resolveSibling("."+target.getFileName()+".upload");
        Files.createFile(temporary);
        try {
            Files.copy(input,temporary,StandardCopyOption.REPLACE_EXISTING);
            resolve(key);
            // No replacement: immutable keys must not overwrite an existing object.
            Files.move(temporary,target);
        } finally { Files.deleteIfExists(temporary); }
    }
    public boolean delete(String key) throws IOException {
        Path target=resolve(key);
        Files.deleteIfExists(target.resolveSibling("."+target.getFileName()+".upload"));
        try { Files.delete(target); return true; } catch(NoSuchFileException absent){return false;}
    }
}
