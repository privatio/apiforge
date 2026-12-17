package com.apiforge.runner.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SsrfGuardTest {

    private final SsrfGuard guard = new SsrfGuard(Set.of());

    @ParameterizedTest
    @ValueSource(strings = {
            "http://127.0.0.1/admin",
            "http://localhost/x",
            "http://10.0.0.5/",
            "http://172.16.0.1/",
            "http://192.168.1.1/",
            "http://169.254.169.254/latest/meta-data/",
            "http://100.64.0.1/",
            "http://0.0.0.0/",
            "http://[::1]/",
            "http://[fd00::1]/"
    })
    void blocksInternalDestinations(String url) {
        assertThrows(BlockedDestinationException.class, () -> guard.check(URI.create(url)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"file:///etc/passwd", "ftp://example.com/", "gopher://example.com/"})
    void blocksNonHttpSchemes(String url) {
        assertThrows(BlockedDestinationException.class, () -> guard.check(URI.create(url)));
    }

    @Test
    void allowsPublicAddress() {
        assertDoesNotThrow(() -> guard.check(URI.create("https://93.184.216.34/")));
    }

    @Test
    void allowListBypassesAddressCheck() {
        SsrfGuard withSandbox = new SsrfGuard(Set.of("localhost"));
        assertDoesNotThrow(() -> withSandbox.check(URI.create("http://localhost:8080/ok")));
    }
}
