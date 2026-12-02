package com.ratvic.artifacts.storage;

/** Object storage seam. Local disk now; an S3-compatible implementation drops in here. */
public interface StorageService {

    void put(String key, byte[] content);

    byte[] get(String key);

    void delete(String key);

    String describe();
}
