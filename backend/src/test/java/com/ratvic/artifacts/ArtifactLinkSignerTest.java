package com.ratvic.artifacts;

import com.ratvic.config.SecurityProperties;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ArtifactLinkSignerTest {

    private final ArtifactLinkSigner signer = new ArtifactLinkSigner(new SecurityProperties(
            "artifact-signing-secret-with-32-bytes-minimum", Duration.ofMinutes(15), Duration.ofDays(7),
            "ratvic_refresh", false));

    @Test
    void verifiesItsOwnLinks() {
        UUID artifactId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String token = signer.sign(artifactId, userId, Instant.now().plusSeconds(600));

        var verified = signer.verify(token).orElseThrow();
        assertThat(verified.artifactId()).isEqualTo(artifactId);
        assertThat(verified.userId()).isEqualTo(userId);
    }

    @Test
    void rejectsTamperedTokens() {
        UUID artifactId = UUID.randomUUID();
        String token = signer.sign(artifactId, UUID.randomUUID(), Instant.now().plusSeconds(600));

        assertThat(signer.verify(token.substring(0, token.length() - 2) + "AA")).isEmpty();
        assertThat(signer.verify(token + "x")).isEmpty();
        assertThat(signer.verify("garbage")).isEmpty();
        assertThat(signer.verify(null)).isEmpty();
    }

    @Test
    void rejectsExpiredLinks() {
        String token = signer.sign(UUID.randomUUID(), UUID.randomUUID(), Instant.now().minusSeconds(5));
        assertThat(signer.verify(token)).isEmpty();
    }
}
