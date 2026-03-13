package com.smsmaster.provider;

import com.smsmaster.config.SmsProperties;
import com.smsmaster.domain.SmsProvider;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;
import software.amazon.awssdk.services.sns.model.SnsException;

/**
 * SMS provider backed by AWS SNS (Simple Notification Service).
 *
 * <p>Active when {@code app.sms.provider=AWS_SNS}.
 * Uses direct SMS (not topic-based) when {@code awsSnsTopicArn} is blank.
 */
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "AWS_SNS")
public class AwsSnsSmsProvider implements SmsSenderProvider {

    private static final Logger log = LoggerFactory.getLogger(AwsSnsSmsProvider.class);

    private final SmsProperties props;
    private SnsClient snsClient;

    public AwsSnsSmsProvider(SmsProperties props) {
        this.props = props;
    }

    @PostConstruct
    void init() {
        snsClient = SnsClient.builder()
            .region(Region.of(props.getAwsRegion()))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(props.getAwsAccessKey(), props.getAwsSecretKey())))
            .build();
        log.info("AWS SNS provider initialised, region={}", props.getAwsRegion());
    }

    @PreDestroy
    void shutdown() {
        if (snsClient != null) snsClient.close();
    }

    @Override
    public String send(String to, String from, String body) {
        try {
            PublishRequest.Builder req = PublishRequest.builder()
                .message(body);

            if (props.getAwsSnsTopicArn() != null && !props.getAwsSnsTopicArn().isBlank()) {
                req.topicArn(props.getAwsSnsTopicArn());
            } else {
                // Direct SMS to phone number
                req.phoneNumber(to);
            }

            PublishResponse response = snsClient.publish(req.build());
            log.info("AWS SNS: sent messageId={} to={}", response.messageId(), to);
            return response.messageId();
        } catch (SnsException ex) {
            throw new SmsSendProviderException("AWS SNS error: " + ex.awsErrorDetails().errorMessage(), ex);
        }
    }

    @Override
    public SmsProvider providerName() {
        return SmsProvider.AWS_SNS;
    }

    @Override
    public boolean isHealthy() {
        try {
            snsClient.listTopics();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
