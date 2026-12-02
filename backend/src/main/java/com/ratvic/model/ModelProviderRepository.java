package com.ratvic.model;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ModelProviderRepository extends JpaRepository<ModelProvider, UUID> {

    Optional<ModelProvider> findByKey(String key);
}
