package com.apiforge.runner.security;

import com.apiforge.runner.config.RunnerProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Blocks requests to local, private, link-local and cloud-metadata destinations (SSRF).
 * Hosts listed in the allow-list (e.g. the Docker sandbox) bypass the address check.
 *
 * Known limit: the name is resolved here and again by the HTTP client (DNS rebinding window).
 * Redirects are never followed by the executor, so a redirect cannot reach a blocked target.
 */
@Component
public class SsrfGuard {

    private final Set<String> allowedHosts;

    @Autowired
    public SsrfGuard(RunnerProperties props) {
        this(props.getAllowedHosts().stream()
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .filter(h -> !h.isEmpty())
                .collect(Collectors.toSet()));
    }

    public SsrfGuard(Set<String> allowedHosts) {
        this.allowedHosts = allowedHosts;
    }

    public void check(URI uri) throws BlockedDestinationException {
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new BlockedDestinationException("Only http and https are allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BlockedDestinationException("Missing host");
        }
        if (allowedHosts.contains(host.toLowerCase(Locale.ROOT))) {
            return;
        }
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            // Not blocked: the executor reports the connection failure.
            return;
        }
        for (InetAddress a : addresses) {
            if (isBlocked(a)) {
                throw new BlockedDestinationException("Destination not allowed: " + host);
            }
        }
    }

    static boolean isBlocked(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return true; // includes 169.254.169.254 (cloud metadata)
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            if (b0 == 0) return true;                       // 0.0.0.0/8
            if (b0 == 100 && (b1 & 0xC0) == 64) return true; // 100.64.0.0/10 (CGNAT)
        } else if (b.length == 16) {
            if ((b[0] & 0xFE) == 0xFC) return true;          // fc00::/7 unique local
        }
        return false;
    }
}
