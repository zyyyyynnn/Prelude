package com.prelude.llm;

import com.prelude.test.ExceptionFixtures;
import okhttp3.Dns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomLlmEgressPolicyTest {

    @Test
    void rejectsCustomEndpointWhenDnsResolvesToPrivateAddress() throws Exception {
        Dns privateDns = hostname -> List.of(InetAddress.getByName("127.0.0.1"));
        CustomLlmEgressPolicy policy = new CustomLlmEgressPolicy(
            false,
            false,
            Set.of(443),
            privateDns
        );

        ExceptionFixtures.assertBusinessExceptionMessage(
            () -> policy.validateConfiguredEndpoint("https://models.example.com"),
            "Base URL 域名无法解析或解析结果不安全");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "0.1.2.3", "10.255.255.255", "127.0.0.1", "100.64.0.1", "100.127.255.255",
        "169.254.1.1", "172.16.0.1", "172.31.255.255", "192.0.0.0", "192.0.2.0",
        "192.168.1.1", "198.18.0.1", "198.19.255.255", "198.51.100.1", "203.0.113.1",
        "224.0.0.1", "255.255.255.255"
    })
    void blocksNamedReservedNetworks(String address) throws Exception {
        Dns dns = hostname -> List.of(InetAddress.getByName(address));
        CustomLlmEgressPolicy policy = new CustomLlmEgressPolicy(false, false, Set.of(443), dns);

        assertThatThrownBy(() -> policy.guardedLookup("models.example.com"))
            .isInstanceOf(UnknownHostException.class)
            .hasMessageContaining("Blocked non-public address");
    }

    @ParameterizedTest
    @ValueSource(strings = {"8.8.8.8", "93.184.216.34", "100.63.255.255", "100.128.0.0", "172.15.255.255", "172.32.0.0", "192.0.0.1", "192.0.2.1"})
    void allowsPublicAddressBoundaries(String address) throws Exception {
        Dns dns = hostname -> List.of(InetAddress.getByName(address));
        CustomLlmEgressPolicy policy = new CustomLlmEgressPolicy(false, false, Set.of(443), dns);

        assertThat(policy.guardedLookup("models.example.com"))
            .extracting(InetAddress::getHostAddress)
            .containsExactly(address);
    }

    @Test
    void ipv4NetworkMatchingUsesAllThirtyTwoBits() {
        CustomLlmEgressPolicy.Ipv4Network slash25 =
            new CustomLlmEgressPolicy.Ipv4Network("test", "192.0.2.128/25");
        CustomLlmEgressPolicy.Ipv4Network host =
            new CustomLlmEgressPolicy.Ipv4Network("host", "203.0.113.7/32");

        assertThat(slash25.contains(0xC0000280)).isTrue();
        assertThat(slash25.contains(0xC00002FF)).isTrue();
        assertThat(slash25.contains(0xC000027F)).isFalse();
        assertThat(host.contains(0xCB007107)).isTrue();
        assertThat(host.contains(0xCB007108)).isFalse();
    }

    @Test
    void runtimeClientRejectsDnsRebindingAfterConfigurationValidation() throws Exception {
        AtomicInteger lookups = new AtomicInteger();
        Dns rebindingDns = hostname -> {
            if (lookups.getAndIncrement() == 0) {
                return List.of(InetAddress.getByName("93.184.216.34"));
            }
            return List.of(InetAddress.getByName("127.0.0.1"));
        };
        CustomLlmEgressPolicy policy = new CustomLlmEgressPolicy(
            false,
            false,
            Set.of(443),
            rebindingDns
        );

        policy.validateConfiguredEndpoint("https://models.example.com");
        EgressHttpClientFactory factory = new EgressHttpClientFactory(policy);
        okhttp3.Request request = new okhttp3.Request.Builder()
            .url("https://models.example.com/v1/chat/completions")
            .build();

        assertThatThrownBy(() -> factory.runtimeClient().newCall(request).execute())
            .isInstanceOf(UnknownHostException.class)
            .hasMessageContaining("Blocked non-public address");
    }

    @Test
    void discoveryClientUsesTheSamePerLookupDnsGuard() throws Exception {
        AtomicInteger lookups = new AtomicInteger();
        Dns rebindingDns = hostname -> {
            if (lookups.getAndIncrement() == 0) {
                return List.of(InetAddress.getByName("93.184.216.34"));
            }
            return List.of(InetAddress.getByName("10.0.0.8"));
        };
        CustomLlmEgressPolicy policy = new CustomLlmEgressPolicy(
            false,
            false,
            Set.of(443),
            rebindingDns
        );

        policy.validateConfiguredEndpoint("https://models.example.com");
        EgressHttpClientFactory factory = new EgressHttpClientFactory(policy);
        okhttp3.Request request = new okhttp3.Request.Builder()
            .url("https://models.example.com/models")
            .build();

        assertThatThrownBy(() -> factory.discoveryClient().newCall(request).execute())
            .isInstanceOf(UnknownHostException.class)
            .hasMessageContaining("Blocked non-public address");
    }
}
