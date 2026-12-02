package com.ratvic.model;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModelConfigurationRepository extends JpaRepository<ModelConfiguration, UUID> {

    Optional<ModelConfiguration> findByModelKey(String modelKey);

    List<ModelConfiguration> findByEnabledTrueOrderByDisplayNameAsc();

    List<ModelConfiguration> findByEnabledTrueAndDefaultModelTrue();
}
