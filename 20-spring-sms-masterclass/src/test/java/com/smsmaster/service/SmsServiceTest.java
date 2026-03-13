package com.smsmaster.service;

import com.smsmaster.config.SmsProperties;
import com.smsmaster.domain.SmsRecord;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;
import com.smsmaster.dto.*;
import com.smsmaster.exception.SmsNotFoundException;
import com.smsmaster.exception.SmsSendException;
import com.smsmaster.provider.MockSmsProvider;
import com.smsmaster.provider.SmsSendProviderException;
import com.smsmaster.provider.SmsSenderProvider;
import com.smsmaster.repository.SmsRecordRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SmsService unit tests")
class SmsServiceTest {

    @Mock SmsSenderProvider provider;
    @Mock SmsRecordRepository repository;

    SmsService service;

    @BeforeEach
    void setUp() {
        SmsProperties props = new SmsProperties();
        props.setMaxRetryAttempts(3);
        props.setOtpLength(6);
        props.setOtpExpiryMinutes(10);

        when(provider.providerName()).thenReturn(com.smsmaster.domain.SmsProvider.MOCK);
        when(repository.save(any(SmsRecord.class))).thenAnswer(inv -> {
            SmsRecord r = inv.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID().toString());
            return r;
        });

        service = new SmsService(provider, repository, props, new SimpleMeterRegistry());
    }

    // ── sendSms ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendSms: record saved with SENT status")
    void sendSms_success() {
        when(provider.send(any(), any(), any())).thenReturn("MOCK-001");

        SendSmsRequest req = new SendSmsRequest(
            "+14155552671", null, "Hello World", SmsType.TRANSACTIONAL, "corr-1");

        SmsResponse response = service.sendSms(req);

        assertThat(response.status()).isEqualTo(SmsStatus.SENT);
        assertThat(response.toNumber()).isEqualTo("+14155552671");
        assertThat(response.providerMessageId()).isEqualTo("MOCK-001");
        assertThat(response.correlationId()).isEqualTo("corr-1");
        verify(provider).send(eq("+14155552671"), isNull(), eq("Hello World"));
    }

    @Test
    @DisplayName("sendSms: FAILED status on provider exception")
    void sendSms_providerException_statusFailed() {
        when(provider.send(any(), any(), any()))
            .thenThrow(new SmsSendProviderException("Network error"));

        SendSmsRequest req = new SendSmsRequest(
            "+14155552671", null, "Test", SmsType.TRANSACTIONAL, null);

        assertThatThrownBy(() -> service.sendSms(req))
            .isInstanceOf(SmsSendException.class);

        ArgumentCaptor<SmsRecord> captor = ArgumentCaptor.forClass(SmsRecord.class);
        verify(repository, atLeastOnce()).save(captor.capture());
        List<SmsRecord> saved = captor.getAllValues();
        SmsRecord last = saved.get(saved.size() - 1);
        assertThat(last.getStatus()).isIn(SmsStatus.FAILED, SmsStatus.PERMANENTLY_FAILED);
        assertThat(last.getFailureReason()).contains("Network error");
    }

    // ── sendBulk ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendBulk: returns one response per message")
    void sendBulk_returnsAllResponses() {
        when(provider.send(any(), any(), any()))
            .thenReturn("MOCK-A", "MOCK-B", "MOCK-C");

        BulkSmsRequest bulk = new BulkSmsRequest(List.of(
            new SendSmsRequest("+14151111111", null, "Msg 1", SmsType.BULK, null),
            new SendSmsRequest("+14152222222", null, "Msg 2", SmsType.BULK, null),
            new SendSmsRequest("+14153333333", null, "Msg 3", SmsType.BULK, null)
        ));

        List<SmsResponse> responses = service.sendBulk(bulk);

        assertThat(responses).hasSize(3);
        assertThat(responses).allMatch(r -> r.status() == SmsStatus.SENT);
        verify(provider, times(3)).send(any(), any(), any());
    }

    // ── OTP ─────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sendOtp: generates numeric code and sends OTP SMS")
    void sendOtp_generatesCode() {
        when(provider.send(any(), any(), any())).thenReturn("MOCK-OTP");

        OtpRequest req = new OtpRequest("+14155552671", "otp-corr");
        SmsResponse resp = service.sendOtp(req);

        assertThat(resp.status()).isEqualTo(SmsStatus.SENT);
        assertThat(resp.toNumber()).isEqualTo("+14155552671");

        // Verify the body sent to provider contains "verification code"
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(provider).send(eq("+14155552671"), isNull(), bodyCaptor.capture());
        assertThat(bodyCaptor.getValue()).contains("verification code");
    }

    @Test
    @DisplayName("verifyOtp: returns false when no active OTP found")
    void verifyOtp_noActiveOtp_returnsFalse() {
        when(repository.findActiveOtp(any(), any())).thenReturn(List.of());

        OtpVerifyRequest req = new OtpVerifyRequest("+14155552671", "123456");
        boolean result = service.verifyOtp(req);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("verifyOtp: returns true and marks record DELIVERED on match")
    void verifyOtp_correctCode_returnsTrue() {
        SmsRecord otpRecord = new SmsRecord();
        otpRecord.setId(UUID.randomUUID().toString());
        otpRecord.setOtpCode("654321");
        otpRecord.setStatus(SmsStatus.SENT);
        when(repository.findActiveOtp(any(), any())).thenReturn(List.of(otpRecord));

        OtpVerifyRequest req = new OtpVerifyRequest("+14155552671", "654321");
        boolean result = service.verifyOtp(req);

        assertThat(result).isTrue();
        assertThat(otpRecord.getStatus()).isEqualTo(SmsStatus.DELIVERED);
        verify(repository).save(otpRecord);
    }

    // ── retryFailed ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("retryFailed: throws IllegalStateException if status is not FAILED")
    void retryFailed_notFailed_throws() {
        SmsRecord r = new SmsRecord();
        r.setId("test-id");
        r.setStatus(SmsStatus.SENT);
        when(repository.findById("test-id")).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> service.retryFailed("test-id"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("not in FAILED state");
    }

    @Test
    @DisplayName("retryFailed: throws SmsNotFoundException for unknown id")
    void retryFailed_notFound_throws() {
        when(repository.findById("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.retryFailed("nope"))
            .isInstanceOf(SmsNotFoundException.class);
    }

    // ── getStatus ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getStatus: returns correct DTO")
    void getStatus_existing() {
        SmsRecord r = new SmsRecord();
        r.setId("id-1");
        r.setToNumber("+14155552671");
        r.setBody("Test");
        r.setSmsType(SmsType.TRANSACTIONAL);
        r.setStatus(SmsStatus.SENT);
        r.setProvider(com.smsmaster.domain.SmsProvider.MOCK);
        r.setAttempts(1);
        r.setMaxAttempts(3);
        when(repository.findById("id-1")).thenReturn(Optional.of(r));

        SmsStatusDto dto = service.getStatus("id-1");

        assertThat(dto.id()).isEqualTo("id-1");
        assertThat(dto.status()).isEqualTo(SmsStatus.SENT);
        assertThat(dto.toNumber()).isEqualTo("+14155552671");
    }

    @Test
    @DisplayName("getStatus: throws SmsNotFoundException for unknown id")
    void getStatus_notFound() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getStatus("nope"))
            .isInstanceOf(SmsNotFoundException.class);
    }
}
