package com.smsmaster.provider;

import com.smsmaster.domain.SmsProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MockSmsProvider unit tests")
class MockSmsProviderTest {

    private final MockSmsProvider provider = new MockSmsProvider();

    @Test
    @DisplayName("send: returns a non-null MOCK- prefixed message ID")
    void send_returnsMessageId() {
        String id = provider.send("+14155552671", "+15005550006", "Hello");
        assertThat(id).isNotNull().startsWith("MOCK-");
    }

    @Test
    @DisplayName("send: each call returns a unique message ID")
    void send_uniqueIds() {
        String id1 = provider.send("+14155552671", null, "Msg 1");
        String id2 = provider.send("+14155552671", null, "Msg 2");
        assertThat(id1).isNotEqualTo(id2);
    }

    @Test
    @DisplayName("providerName: returns MOCK")
    void providerName_returnsMock() {
        assertThat(provider.providerName()).isEqualTo(SmsProvider.MOCK);
    }

    @Test
    @DisplayName("isHealthy: always returns true")
    void isHealthy_alwaysTrue() {
        assertThat(provider.isHealthy()).isTrue();
    }

    @Test
    @DisplayName("send: OTP body is accepted and logged")
    void send_otpBody() {
        String body = "Your code is 123456. Expires in 10 minutes.";
        String id = provider.send("+14155559999", null, body);
        assertThat(id).isNotNull();
    }
}
