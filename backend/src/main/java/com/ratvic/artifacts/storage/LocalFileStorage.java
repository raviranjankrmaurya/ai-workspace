package com.ratvic.artifacts.storage;

import com.ratvic.common.exception.NotFoundException;
import com.ratvic.config.StorageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Filesystem storage rooted at {@code app.storage.local-dir}. Keys are validated so a crafted
 * key can never escape the root directory.
 */
public class LocalFileStorage implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

    private final Path root;

    public LocalFileStorage(StorageProperties properties) {
        this.root = Path.of(properties.localDirOrDefault()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
            log.info("Artifact storage rooted at {}", root);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not create the artifact storage directory: " + root, ex);
        }
    }

    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return target;
    }

    @Override
    public void put(String key, byte[] content) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Path temp = Files.createTempFile(target.getParent(), "artifact-", ".tmp");
            Files.write(temp, content);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store artifact " + key, ex);
        }
    }

    @Override
    public byte[] get(String key) {
        Path target = resolve(key);
        if (!Files.exists(target)) {
            throw new NotFoundException("Artifact content not found.");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read artifact " + key, ex);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ex) {
            log.warn("Could not delete artifact {}", key);
        }
    }

    @Override
    public String describe() {
        return "local:" + root;
    }
}
