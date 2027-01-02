package com.makerverse.platform.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;

/** Resolves the source identity used for abuse controls without trusting client-provided chains. */
@Component
public final class ClientAddressResolver {
    public static final String CLIENT_ADDRESS_HEADER = "X-Makerverse-Client-IP";

    private final boolean proxyMode;
    private final List<Cidr> trustedProxies;

    public ClientAddressResolver(
            @Value("${makerverse.security.trusted-proxy.enabled:false}") boolean proxyMode,
            @Value("${makerverse.security.trusted-proxy.cidrs:}") String trustedProxyCidrs) {
        this.proxyMode = proxyMode;
        this.trustedProxies = parseCidrs(trustedProxyCidrs);
        if (proxyMode && trustedProxies.isEmpty()) {
            throw new IllegalArgumentException("Trusted proxy mode requires at least one trusted proxy CIDR");
        }
        if (!proxyMode && !trustedProxies.isEmpty()) {
            throw new IllegalArgumentException("Trusted proxy CIDRs require trusted proxy mode to be enabled");
        }
    }

    public String resolve(HttpServletRequest request) {
        byte[] peer = parseAddress(request.getRemoteAddr());
        String peerAddress = formatAddress(peer);
        if (!proxyMode || trustedProxies.stream().noneMatch(cidr -> cidr.contains(peer))) {
            return peerAddress;
        }

        Enumeration<String> values = request.getHeaders(CLIENT_ADDRESS_HEADER);
        if (values == null || !values.hasMoreElements()) throw new InvalidForwardedClientAddress();
        String value = values.nextElement();
        if (values.hasMoreElements() || value == null || value.indexOf(',') >= 0) {
            throw new InvalidForwardedClientAddress();
        }
        try {
            return formatAddress(parseAddress(value));
        } catch (IllegalArgumentException malformed) {
            throw new InvalidForwardedClientAddress();
        }
    }

    private static List<Cidr> parseCidrs(String configuration) {
        if (configuration == null || configuration.isBlank()) return List.of();
        String[] entries = configuration.split(",", -1);
        List<Cidr> ranges = new ArrayList<>(entries.length);
        for (String entry : entries) {
            String value = entry.trim();
            if (value.isEmpty()) throw new IllegalArgumentException("Trusted proxy CIDR list contains an empty entry");
            int slash = value.indexOf('/');
            if (slash != value.lastIndexOf('/')) throw new IllegalArgumentException("Invalid trusted proxy CIDR");
            String addressText = slash < 0 ? value : value.substring(0, slash);
            byte[] address = parseAddress(addressText);
            if (addressText.indexOf(':') >= 0 && address.length != 16) {
                throw new IllegalArgumentException("IPv4-mapped IPv6 proxy CIDRs are unsupported");
            }
            int bits = address.length * 8;
            if (slash >= 0) {
                String prefixText = value.substring(slash + 1);
                if (prefixText.isEmpty() || !prefixText.chars().allMatch(ClientAddressResolver::asciiDigit)) {
                    throw new IllegalArgumentException("Invalid trusted proxy CIDR prefix");
                }
                try {
                    bits = Integer.parseInt(prefixText);
                } catch (NumberFormatException malformed) {
                    throw new IllegalArgumentException("Invalid trusted proxy CIDR prefix", malformed);
                }
                if (bits < 1 || bits > address.length * 8) throw new IllegalArgumentException("Trusted proxy CIDR prefix is out of range");
            }
            ranges.add(new Cidr(address, bits));
        }
        return List.copyOf(ranges);
    }

    private static boolean asciiDigit(int value) {
        return value >= '0' && value <= '9';
    }

    private static byte[] parseAddress(String value) {
        if (value == null || value.isEmpty() || value.length() > 45 || !value.equals(value.trim()) || value.indexOf('%') >= 0) {
            throw new IllegalArgumentException("Invalid IP address");
        }
        if (value.indexOf(':') < 0) {
            String[] octets = value.split("\\.", -1);
            if (octets.length != 4) throw new IllegalArgumentException("Invalid IPv4 address");
            byte[] bytes = new byte[4];
            for (int i = 0; i < octets.length; i++) {
                if (octets[i].isEmpty() || octets[i].length() > 3
                        || !octets[i].chars().allMatch(ClientAddressResolver::asciiDigit)
                        || (octets[i].length() > 1 && octets[i].charAt(0) == '0')) {
                    throw new IllegalArgumentException("Invalid IPv4 address");
                }
                int octet;
                try { octet = Integer.parseInt(octets[i]); }
                catch (NumberFormatException malformed) { throw new IllegalArgumentException("Invalid IPv4 address", malformed); }
                if (octet > 255) throw new IllegalArgumentException("Invalid IPv4 address");
                bytes[i] = (byte) octet;
            }
            return bytes;
        }
        if (!value.matches("[0-9A-Fa-f:.]+")) throw new IllegalArgumentException("Invalid IPv6 address");
        try {
            byte[] bytes = InetAddress.getByName(value).getAddress();
            if (bytes.length != 16 && bytes.length != 4) throw new IllegalArgumentException("Invalid IPv6 address");
            return bytes;
        } catch (UnknownHostException malformed) {
            throw new IllegalArgumentException("Invalid IPv6 address", malformed);
        }
    }

    private static String formatAddress(byte[] address) {
        try { return InetAddress.getByAddress(address).getHostAddress(); }
        catch (UnknownHostException impossible) { throw new IllegalStateException(impossible); }
    }

    private static final class Cidr {
        private final byte[] network;
        private final int prefixBits;

        private Cidr(byte[] address, int prefixBits) {
            this.network = address.clone();
            this.prefixBits = prefixBits;
            int wholeBytes = prefixBits / 8;
            int remainingBits = prefixBits % 8;
            if (remainingBits != 0) network[wholeBytes] &= (byte) (0xff << (8 - remainingBits));
            for (int i = wholeBytes + (remainingBits == 0 ? 0 : 1); i < network.length; i++) network[i] = 0;
            // Reject ambiguous declarations rather than silently widening a trusted peer.
            if (!Arrays.equals(address, network)) {
                throw new IllegalArgumentException("Trusted proxy CIDR must use its network address");
            }
        }

        private boolean contains(byte[] address) {
            if (address.length != network.length) return false;
            int wholeBytes = prefixBits / 8;
            for (int i = 0; i < wholeBytes; i++) if (address[i] != network[i]) return false;
            int remainingBits = prefixBits % 8;
            if (remainingBits == 0) return true;
            int mask = 0xff << (8 - remainingBits);
            return (address[wholeBytes] & mask) == (network[wholeBytes] & mask);
        }
    }

    public static final class InvalidForwardedClientAddress extends RuntimeException { }
}
