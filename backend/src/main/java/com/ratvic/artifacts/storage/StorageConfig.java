package com.ratvic.artifacts.storage;

import com.ratvic.config.StorageProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfig {

    @Bean
    public StorageService storageService(StorageProperties properties) {
        return new LocalFileStorage(properties);
    }
}
