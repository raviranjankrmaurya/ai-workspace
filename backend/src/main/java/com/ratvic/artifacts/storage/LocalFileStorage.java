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
        Path configured = Path.of(properties.localDirOrDefault()).toAbsolutePath().normalize();
        this.root = prepare(configured);
    }

    /**
     * Artifacts are a secondary feature: an unwritable directory must not stop the API from booting.
     * The configured path is tried first, then a directory under the JVM temp dir. The chosen path is
     * logged, and {@link #describe()} reports it so /diagnose can show where files actually land.
     */
    private static Path prepare(Path configured) {
        try {
            Files.createDirectories(configured);
            log.info("Artifact storage rooted at {}", configured);
            return configured;
        } catch (IOException | SecurityException ex) {
            log.warn("Artifact directory {} is not writable ({}). Falling back to a temporary directory: "
                    + "documents will not survive a restart or redeploy. Mount a persistent disk and set "
                    + "ARTIFACT_STORAGE_DIR to a path on it to keep them.", configured, ex.toString());
        }
        Path fallback = Path.of(System.getProperty("java.io.tmpdir"), "ratvic-artifacts")
                .toAbsolutePath().normalize();
        try {
            Files.createDirectories(fallback);
            log.warn("Artifact storage rooted at {} (ephemeral)", fallback);
            return fallback;
        } catch (IOException | SecurityException ex) {
            throw new IllegalStateException(
                    "Could not create any artifact storage directory (tried " + configured + " and " + fallback
                            + "). Set ARTIFACT_STORAGE_DIR to a writable path.", ex);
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
