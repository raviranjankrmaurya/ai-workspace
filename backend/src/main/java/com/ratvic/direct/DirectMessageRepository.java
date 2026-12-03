package com.ratvic.direct;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DirectMessageRepository extends JpaRepository<DirectMessage, UUID> {

    List<DirectMessage> findByThreadIdOrderByCreatedAtAsc(UUID threadId);

    DirectMessage findFirstByThreadIdOrderByCreatedAtDesc(UUID threadId);
}
