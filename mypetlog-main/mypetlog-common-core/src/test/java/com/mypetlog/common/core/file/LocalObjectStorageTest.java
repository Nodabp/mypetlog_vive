package com.mypetlog.common.core.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class LocalObjectStorageTest {
    @TempDir Path directory;
    StorageProperties properties(Path root){
        var p=new StorageProperties();p.setDriver("local");p.setNamespace("development");p.setRoot(root.toString());p.setPublicBase("http://localhost:8090/uploads");return p;
    }
    @Test void persistsAcrossInstancesAndDeleteIsIdempotent() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        storage.put("board/1/original.png",new ByteArrayInputStream(new byte[]{1,2,3}));
        var reopened=new LocalObjectStorage(properties(directory));
        assertArrayEquals(new byte[]{1,2,3},Files.readAllBytes(directory.resolve("board/1/original.png")));
        assertEquals("LOCAL:development",reopened.provider());
        assertEquals("http://localhost:8090/uploads/board/1/original.png",reopened.publicUrl("board/1/original.png"));
        assertTrue(reopened.delete("board/1/original.png"));assertFalse(reopened.delete("board/1/original.png"));
    }
    @Test void refusesOverwriteAndPreservesOriginal() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        storage.put("photo.png",new ByteArrayInputStream(new byte[]{1}));
        assertThrows(FileAlreadyExistsException.class,()->storage.put("photo.png",new ByteArrayInputStream(new byte[]{2})));
        assertArrayEquals(new byte[]{1},Files.readAllBytes(directory.resolve("photo.png")));
    }
    @Test void rejectsTraversalAndAbsolutePaths() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        for(String key:new String[]{"../outside.png","/absolute.png","a/../b.png","a\\b.png","a//b.png","C:/file.png","a/./file.png","a\n.png"}) {
            assertThrows(IllegalArgumentException.class,()->storage.put(key,InputStream.nullInputStream()),key);
            assertThrows(IllegalArgumentException.class,()->storage.delete(key),key);
        }
    }
    @Test void interruptedWriteLeavesNoPublishedFile() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        assertThrows(IOException.class,()->storage.put("photo.png",new InputStream(){public int read()throws IOException{throw new IOException("Synthetic failure");}}));
        try(var files=Files.list(directory)){assertEquals(0,files.count());}
    }
    @Test void identityDoesNotDependOnMachinePath() throws Exception {
        assertEquals(new LocalObjectStorage(properties(directory.resolve("a"))).identity(),new LocalObjectStorage(properties(directory.resolve("b"))).identity());
    }
    @Test void existingDirectoryIsNotTreatedAsAbsentFile() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        Files.createDirectories(directory.resolve("photo.png/child"));
        assertThrows(IOException.class,()->storage.delete("photo.png"));
    }
    @Test void recoveryDeletesStagedBytesLeftByTerminatedProcess() throws Exception {
        var storage=new LocalObjectStorage(properties(directory));
        Files.write(directory.resolve(".photo.png.upload"),new byte[]{1});
        assertFalse(storage.delete("photo.png"));assertFalse(Files.exists(directory.resolve(".photo.png.upload")));
    }
}
