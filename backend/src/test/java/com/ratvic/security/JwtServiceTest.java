package com.ratvic.security;

import com.ratvic.config.SecurityProperties;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private SecurityProperties properties(String secret) {
        return new SecurityProperties(secret, Duration.ofMinutes(15), Duration.ofDays(7), "aw_refresh", false);
    }

    @Test
    void issuesAndParsesAccessTokens() {
        JwtService service = new JwtService(properties("unit-test-secret-value-with-32-bytes-minimum"));
        AppUser user = new AppUser("a@example.com", "hash", "A", Role.USER);

        String token = service.issueAccessToken(user);
        var principal = service.parse(token);

        assertThat(principal).isPresent();
        assertThat(principal.get().id()).isEqualTo(user.getId());
        assertThat(principal.get().email()).isEqualTo("a@example.com");
        assertThat(principal.get().role()).isEqualTo(Role.USER);
    }

    @Test
    void rejectsTamperedTokens() {
        JwtService service = new JwtService(properties("unit-test-secret-value-with-32-bytes-minimum"));
        AppUser user = new AppUser("a@example.com", "hash", "A", Role.USER);
        String token = service.issueAccessToken(user);

        assertThat(service.parse(token + "x")).isEmpty();
        assertThat(service.parse("not-a-jwt")).isEmpty();
    }

    @Test
    void rejectsShortSecrets() {
        assertThatThrownBy(() -> new JwtService(properties("too-short")))
                .isInstanceOf(IllegalStateException.class);
    }
}
