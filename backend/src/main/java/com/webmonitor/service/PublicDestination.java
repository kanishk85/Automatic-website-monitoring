package com.webmonitor.service;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;

final class PublicDestination {
    private PublicDestination() {}

    static String normalizeUrl(String input) {
        String url = input.strip();
        return url.matches("(?s)[A-Za-z][A-Za-z0-9+.-]*://.*") ? url : "https://" + url;
    }

    static void validateUrl(String url) {
        if (url.length() > 2048) throw new IllegalArgumentException("The website address is too long.");
        URI uri;
        try {
            uri = URI.create(url).parseServerAuthority();
        } catch (Exception ex) {
            throw new IllegalArgumentException("Enter a valid website address, such as www.example.com.");
        }
        if ((!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Enter a valid HTTP or HTTPS URL without credentials.");
        }
        if (uri.getPort() != -1 && !isWebPort(uri.getPort())) {
            throw new IllegalArgumentException("Use web port 80 or 443.");
        }
        try {
            resolve(uri.getHost());
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }

    static boolean isWebPort(int port) {
        return port == 80 || port == 443;
    }

    static InetAddress[] resolve(String host) throws UnknownHostException {
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException ex) {
            throw new UnknownHostException("Could not find that website. Check the address and try again.");
        }
        if (Arrays.stream(addresses).anyMatch(address -> !isPublic(address))) {
            throw new UnknownHostException("Private and local network addresses are not allowed.");
        }
        return addresses;
    }

    static boolean isPublic(InetAddress address) {
        byte[] bytes = address.getAddress();
        int first = Byte.toUnsignedInt(bytes[0]);
        int second = Byte.toUnsignedInt(bytes[1]);
        int third = Byte.toUnsignedInt(bytes[2]);
        if (bytes.length == 4) {
            return first != 0 && first != 10 && first != 127 && first < 224
                    && !(first == 100 && second >= 64 && second <= 127)
                    && !(first == 169 && second == 254)
                    && !(first == 172 && second >= 16 && second <= 31)
                    && !(first == 192 && (second == 168 || second == 0 && (third == 0 || third == 2)
                        || second == 88 && third == 99))
                    && !(first == 198 && (second == 18 || second == 19 || second == 51 && third == 100))
                    && !(first == 203 && second == 0 && third == 113);
        }
        // Accept global unicast IPv6, excluding special-use, transition and documentation ranges.
        return first >= 0x20 && first <= 0x3f
                && !(first == 0x20 && second == 0x01 && (third <= 1
                    || third == 0x0d && Byte.toUnsignedInt(bytes[3]) == 0xb8))
                && !(first == 0x20 && second == 0x02)
                && !(first == 0x3f && second == 0xff);
    }
}
