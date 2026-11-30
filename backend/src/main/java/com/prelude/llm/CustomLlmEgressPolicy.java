package com.prelude.llm;

import com.prelude.BusinessException;
import okhttp3.Dns;
import okhttp3.HttpUrl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class CustomLlmEgressPolicy {

    private static final Set<String> INTERNAL_HOST_SUFFIXES = Set.of(
        "localhost", ".localhost", ".local", ".internal", ".home", ".lan"
    );

    private final boolean allowHttp;
    private final boolean allowPrivateAddresses;
    private final Set<Integer> allowedPorts;
    private final Dns delegateDns;

    @Autowired
    public CustomLlmEgressPolicy(
        @Value("${prelude.llm.egress.allow-http:false}") boolean allowHttp,
        @Value("${prelude.llm.egress.allow-private-addresses:false}") boolean allowPrivateAddresses,
        @Value("${prelude.llm.egress.allowed-ports:443}") String allowedPorts
    ) {
        this(allowHttp, allowPrivateAddresses, parsePorts(allowedPorts), Dns.SYSTEM);
    }

    CustomLlmEgressPolicy(
        boolean allowHttp,
        boolean allowPrivateAddresses,
        Set<Integer> allowedPorts,
        Dns delegateDns
    ) {
        this.allowHttp = allowHttp;
        this.allowPrivateAddresses = allowPrivateAddresses;
        this.allowedPorts = Set.copyOf(allowedPorts);
        this.delegateDns = delegateDns;
    }

    public java.net.URI requireValidRoot(String endpoint) {
        validateConfiguredEndpoint(endpoint);
        try {
            return java.net.URI.create(endpoint);
        } catch (IllegalArgumentException exception) {
            throw BusinessException.badRequest("Base URL 格式不正确");
        }
    }

    public void validateConfiguredEndpoint(String endpoint) {
        HttpUrl url;
        try {
            url = HttpUrl.get(endpoint);
        } catch (IllegalArgumentException exception) {
            throw BusinessException.badRequest("Base URL 格式不正确");
        }
        validateUrl(url);
        try {
            guardedLookup(url.host());
        } catch (UnknownHostException exception) {
            throw BusinessException.badRequest("Base URL 域名无法解析或解析结果不安全");
        }
    }

    public void validateUrl(HttpUrl url) {
        String scheme = url.scheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !(allowHttp && "http".equals(scheme))) {
            throw BusinessException.badRequest("Base URL 必须使用 HTTPS");
        }
        if (!url.username().isEmpty() || !url.password().isEmpty()
            || url.query() != null || url.fragment() != null) {
            throw BusinessException.badRequest("Base URL 不得包含凭证、查询参数或片段");
        }
        if (!allowedPorts.contains(url.port())) {
            throw BusinessException.badRequest("Base URL 端口不在允许范围内");
        }
        String host = url.host().toLowerCase(Locale.ROOT);
        if (!allowPrivateAddresses && INTERNAL_HOST_SUFFIXES.stream().anyMatch(host::endsWith)) {
            throw BusinessException.badRequest("Base URL 不得指向本机或内部网络");
        }
    }

    public List<InetAddress> guardedLookup(String hostname) throws UnknownHostException {
        List<InetAddress> addresses = delegateDns.lookup(hostname);
        if (addresses == null || addresses.isEmpty()) {
            throw new UnknownHostException("No addresses returned for " + hostname);
        }
        if (!allowPrivateAddresses && addresses.stream().anyMatch(address -> !isPublicAddress(address))) {
            throw new UnknownHostException("Blocked non-public address for " + hostname);
        }
        return addresses;
    }

    private boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress()
            || address.isLinkLocalAddress() || address.isSiteLocalAddress()
            || address.isMulticastAddress()) {
            return false;
        }
        if (address instanceof Inet4Address) {
            return isPublicIpv4(address.getAddress());
        }
        if (address instanceof Inet6Address) {
            return isPublicIpv6(address.getAddress());
        }
        return false;
    }

    private boolean isPublicIpv4(byte[] bytes) {
        int value = (Byte.toUnsignedInt(bytes[0]) << 24)
            | (Byte.toUnsignedInt(bytes[1]) << 16)
            | (Byte.toUnsignedInt(bytes[2]) << 8)
            | Byte.toUnsignedInt(bytes[3]);
        return BLOCKED_IPV4_NETWORKS.stream().noneMatch(network -> network.contains(value));
    }

    static final class Ipv4Network {
        private final int network;
        private final int prefixLength;

        Ipv4Network(String name, String cidr) {
            String[] parts = cidr.split("/");
            String[] octets = parts[0].split("\\.");
            if (parts.length != 2 || octets.length != 4) {
                throw new IllegalArgumentException("Invalid IPv4 network " + name + ": " + cidr);
            }
            int address = 0;
            for (String octet : octets) {
                address = (address << 8) | Integer.parseInt(octet);
            }
            int prefix = Integer.parseInt(parts[1]);
            if (prefix < 0 || prefix > 32) {
                throw new IllegalArgumentException("Invalid IPv4 prefix for " + name + ": " + cidr);
            }
            this.network = address;
            this.prefixLength = prefix;
        }

        boolean contains(int address) {
            int mask = prefixLength == 0 ? 0 : 0xffffffff << (32 - prefixLength);
            return (address & mask) == (network & mask);
        }
    }

    private static final List<Ipv4Network> BLOCKED_IPV4_NETWORKS = List.of(
        new Ipv4Network("this-network", "0.0.0.0/8"),
        new Ipv4Network("private-10", "10.0.0.0/8"),
        new Ipv4Network("loopback", "127.0.0.0/8"),
        new Ipv4Network("multicast-reserved", "224.0.0.0/3"),
        new Ipv4Network("cgnat", "100.64.0.0/10"),
        new Ipv4Network("link-local", "169.254.0.0/16"),
        new Ipv4Network("private-172", "172.16.0.0/12"),
        new Ipv4Network("ietf-protocol", "192.0.0.0/32"),
        new Ipv4Network("test-net-1", "192.0.2.0/32"),
        new Ipv4Network("private-192-168", "192.168.0.0/16"),
        new Ipv4Network("benchmarking", "198.18.0.0/15"),
        new Ipv4Network("test-net-2", "198.51.100.0/24"),
        new Ipv4Network("test-net-3", "203.0.113.0/24")
    );

    private boolean isPublicIpv6(byte[] bytes) {
        int first = Byte.toUnsignedInt(bytes[0]);
        int second = Byte.toUnsignedInt(bytes[1]);
        if (isIpv4Mapped(bytes)) {
            return isPublicIpv4(Arrays.copyOfRange(bytes, 12, 16));
        }
        if (isIpv4Compatible(bytes)) {
            return isPublicIpv4(Arrays.copyOfRange(bytes, 12, 16));
        }
        if (first == 0x20 && second == 0x02) return false;
        if (isNat64WellKnownPrefix(bytes)) return false;
        if ((first & 0xfe) == 0xfc) return false;
        if (first == 0x20 && second == 0x01 && isBlocked2001Block(bytes)) {
            return false;
        }
        return true;
    }

    private static boolean isBlocked2001Block(byte[] bytes) {
        int third = Byte.toUnsignedInt(bytes[2]);
        int fourth = Byte.toUnsignedInt(bytes[3]);
        return (third == 0x00 && fourth == 0x00)
            || (third == 0x0d && fourth == 0xb8)
            || (third == 0x00 && (fourth == 0x02 || fourth == 0x10));
    }

    private boolean isIpv4Mapped(byte[] bytes) {
        for (int index = 0; index < 10; index++) {
            if (bytes[index] != 0) return false;
        }
        return Byte.toUnsignedInt(bytes[10]) == 0xff && Byte.toUnsignedInt(bytes[11]) == 0xff;
    }

    private boolean isIpv4Compatible(byte[] bytes) {
        for (int index = 0; index < 12; index++) {
            if (bytes[index] != 0) return false;
        }
        return true;
    }

    private boolean isNat64WellKnownPrefix(byte[] bytes) {
        if (Byte.toUnsignedInt(bytes[0]) != 0x00 || Byte.toUnsignedInt(bytes[1]) != 0x64
            || Byte.toUnsignedInt(bytes[2]) != 0xff || Byte.toUnsignedInt(bytes[3]) != 0x9b) {
            return false;
        }
        for (int index = 4; index < 12; index++) {
            if (bytes[index] != 0) return false;
        }
        return true;
    }

    private static Set<Integer> parsePorts(String configured) {
        LinkedHashSet<Integer> ports = new LinkedHashSet<>();
        Arrays.stream(configured.split(","))
            .map(String::trim)
            .filter(value -> !value.isEmpty())
            .forEach(value -> {
                try {
                    int port = Integer.parseInt(value);
                    if (port < 1 || port > 65535) {
                        throw new NumberFormatException();
                    }
                    ports.add(port);
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("Invalid prelude.llm.egress.allowed-ports value: " + value);
                }
            });
        if (ports.isEmpty()) {
            throw new IllegalArgumentException("prelude.llm.egress.allowed-ports must not be empty");
        }
        return ports;
    }
}
