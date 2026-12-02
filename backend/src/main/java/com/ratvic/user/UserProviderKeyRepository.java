package com.ratvic.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserProviderKeyRepository extends JpaRepository<UserProviderKey, UUID> {

    List<UserProviderKey> findByUserIdOrderByProviderKeyAsc(UUID userId);

    Optional<UserProviderKey> findByUserIdAndProviderKey(UUID userId, String providerKey);

    void deleteByUserIdAndProviderKey(UUID userId, String providerKey);
}
