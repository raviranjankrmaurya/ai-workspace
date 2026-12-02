package com.ratvic.common.net;

import com.ratvic.common.exception.BadRequestException;

import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;

/**
 * Blocks server-side fetches of private, loopback and link-local addresses (SSRF guard).
 *
 * <p>If a host cannot be resolved the request is refused (fail closed): a fetch that cannot be
 * validated should not be attempted. The resolver is injectable so the policy can be tested.</p>
 */
public final class UrlGuard {

    /** Hostname resolver seam, defaulting to the JVM resolver. */
    public interface AddressResolver {
        InetAddress[] resolve(String host) throws Exception;
    }

    private UrlGuard() {
    }

    public static URI requirePublicHttpUrl(String raw) {
        return requirePublicHttpUrl(raw, InetAddress::getAllByName);
    }

    public static URI requirePublicHttpUrl(String raw, AddressResolver resolver) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("A URL is required.");
        }
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("That is not a valid URL.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BadRequestException("Only http and https URLs are supported.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("That URL has no host.");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        if (lower.equals("localhost") || lower.endsWith(".localhost") || lower.endsWith(".internal")
                || lower.endsWith(".local")) {
            throw new BadRequestException("Internal hosts are not allowed.");
        }
        InetAddress[] addresses;
        try {
            // Literal IPs are checked directly; hostnames go through the resolver.
            addresses = lower.matches("^[0-9.]+$") || lower.contains(":")
                    ? new InetAddress[]{InetAddress.getByName(lower)}
                    : resolver.resolve(lower);
        } catch (Exception ex) {
            throw new BadRequestException("That host could not be resolved.");
        }
        if (addresses == null || addresses.length == 0) {
            throw new BadRequestException("That host could not be resolved.");
        }
        for (InetAddress address : addresses) {
            if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                    || address.isAnyLocalAddress() || address.isMulticastAddress()) {
                throw new BadRequestException("Private network addresses are not allowed.");
            }
        }
        return uri;
    }
}
