package com.fraudgpt.backend.agent;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

final class SafePublicUrlValidator {

    private static final int MAX_URL_LENGTH = 2048;

    private SafePublicUrlValidator() {
    }

    static URI validatePublicHttpsUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("A valid HTTPS URL is required");
        }
        final URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("A valid HTTPS URL is required", exception);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("Only HTTPS URLs are allowed");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("URLs with embedded credentials are not allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("URL must include a valid hostname");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        if (lower.startsWith("[")
                || lower.equals("localhost")
                || lower.endsWith(".localhost")
                || lower.endsWith(".local")
                || lower.endsWith(".internal")
                || lower.endsWith(".test")
                || lower.endsWith(".ts.net")
                || lower.endsWith(".")
                || !lower.contains(".")) {
            throw new IllegalArgumentException("Local, internal, and Tailscale hostnames are blocked");
        }
        if (uri.getPort() != -1 && uri.getPort() != 443) {
            throw new IllegalArgumentException("Only standard HTTPS port 443 is allowed");
        }
        return uri;
    }

    static void assertResolvesToPublicIp(URI uri) {
        final InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(uri.getHost());
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("Hostname could not be resolved", exception);
        }
        if (addresses.length == 0) {
            throw new IllegalArgumentException("Hostname resolved to no IP addresses");
        }
        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new IllegalArgumentException(
                        "Requests to private, loopback, link-local, or Tailscale IPs are blocked");
            }
        }
    }

    static boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address && bytes.length == 4) {
            int b0 = bytes[0] & 0xff;
            int b1 = bytes[1] & 0xff;
            // 0.0.0.0/8, 100.64.0.0/10 (Tailscale/CGNAT), 169.254.0.0/16, 198.18.0.0/15
            if (b0 == 0) return true;
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;
            if (b0 == 169 && b1 == 254) return true;
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return true;
        }
        if (address instanceof Inet6Address && bytes.length == 16) {
            int b0 = bytes[0] & 0xff;
            // Unique local addresses fc00::/7
            if ((b0 & 0xfe) == 0xfc) return true;
        }
        return false;
    }
}
