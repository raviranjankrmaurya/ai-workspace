package com.ratvic.common.net;

import com.ratvic.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlGuardTest {

    private static final UrlGuard.AddressResolver PUBLIC =
            host -> new InetAddress[]{InetAddress.getByName("93.184.216.34")};

    @Test
    void blocksInternalHosts() {
        assertThatThrownBy(() -> UrlGuard.requirePublicHttpUrl("http://localhost:8080/x", PUBLIC))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> UrlGuard.requirePublicHttpUrl("file:///etc/passwd", PUBLIC))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> UrlGuard.requirePublicHttpUrl("http://127.0.0.1/admin", PUBLIC))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> UrlGuard.requirePublicHttpUrl("http://169.254.169.254/latest/meta-data", PUBLIC))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void allowsPublicHttpsUrls() {
        assertThat(UrlGuard.requirePublicHttpUrl("https://example.com/a/b?c=d", PUBLIC).getHost())
                .isEqualTo("example.com");
    }

    @Test
    void failsClosedWhenTheHostCannotBeResolved() {
        UrlGuard.AddressResolver broken = host -> {
            throw new java.net.UnknownHostException(host);
        };
        assertThatThrownBy(() -> UrlGuard.requirePublicHttpUrl("https://nope.invalid/x", broken))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("could not be resolved");
    }
}
