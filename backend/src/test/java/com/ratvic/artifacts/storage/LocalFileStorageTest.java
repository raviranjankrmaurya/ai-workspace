package com.ratvic.artifacts.storage;

import com.ratvic.config.StorageProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalFileStorageTest {

    @Test
    void storesAndReadsUnderTheConfiguredDirectory(@TempDir Path tempDir) {
        LocalFileStorage storage = new LocalFileStorage(new StorageProperties(tempDir.toString(), 1024));

        storage.put("2026/12/doc.pdf", "hello".getBytes(StandardCharsets.UTF_8));

        assertThat(storage.describe()).isEqualTo("local:" + tempDir.toAbsolutePath().normalize());
        assertThat(new String(storage.get("2026/12/doc.pdf"), StandardCharsets.UTF_8)).isEqualTo("hello");
    }

    @Test
    void fallsBackToATemporaryDirectoryWhenThePathIsNotWritable() {
        // /proc is read-only for a non-root process, so creating a directory there fails.
        LocalFileStorage storage = new LocalFileStorage(
                new StorageProperties("/proc/ratvic-not-writable/artifacts", 1024));

        assertThat(storage.describe()).contains("ratvic-artifacts");

        storage.put("doc.txt", "still works".getBytes(StandardCharsets.UTF_8));
        assertThat(new String(storage.get("doc.txt"), StandardCharsets.UTF_8)).isEqualTo("still works");
    }

    @Test
    void rejectsKeysThatEscapeTheRoot(@TempDir Path tempDir) {
        LocalFileStorage storage = new LocalFileStorage(new StorageProperties(tempDir.toString(), 1024));

        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> storage.put("../../etc/passwd", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
