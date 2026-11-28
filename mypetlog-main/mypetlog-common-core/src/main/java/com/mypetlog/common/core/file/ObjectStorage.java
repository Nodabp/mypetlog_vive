package com.mypetlog.common.core.file;

import java.io.*;

/** Byte storage boundary. Implementations must distinguish absence from access/transport failures. */
public interface ObjectStorage {
    String provider();
    String identity();
    String publicUrl(String key);
    void put(String key, InputStream input) throws IOException;
    boolean delete(String key) throws IOException;
}
