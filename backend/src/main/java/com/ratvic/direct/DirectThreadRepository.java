package com.ratvic.direct;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DirectThreadRepository extends JpaRepository<DirectThread, UUID> {

    Optional<DirectThread> findByUserAAndUserB(UUID userA, UUID userB);

    @Query("""
            select t from DirectThread t
            where t.userA = :userId or t.userB = :userId
            order by t.updatedAt desc
            """)
    List<DirectThread> findAllForUser(@Param("userId") UUID userId);
}
