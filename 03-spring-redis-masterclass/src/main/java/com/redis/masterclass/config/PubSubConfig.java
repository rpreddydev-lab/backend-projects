package com.redis.masterclass.config;

import com.redis.masterclass.pubsub.EventSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;

/**
 * Pub/Sub Configuration — Concept: Redis Publish/Subscribe
 *
 * Redis Pub/Sub is a fire-and-forget messaging pattern:
 *
 *   Publisher  → PUBLISH channel message
 *   Subscriber → SUBSCRIBE channel  (or PSUBSCRIBE pattern*)
 *
 * Key characteristics:
 *  - No message persistence. Subscribers that are offline miss messages.
 *    → Use Redis Streams instead if durability / replay is needed.
 *  - Fan-out: one PUBLISH reaches ALL active subscribers on that channel.
 *  - Pattern subscribe (PSUBSCRIBE) matches multiple channels via glob.
 *
 * Spring integration:
 *  RedisMessageListenerContainer manages a dedicated Subscriber connection,
 *  dispatches messages to registered MessageListener beans on a thread pool.
 */
@Configuration
public class PubSubConfig {

    /**
     * Main event channel — all domain events are published here.
     */
    @Bean
    public ChannelTopic eventChannel() {
        return new ChannelTopic("masterclass:events");
    }

    /**
     * Pattern topic — catches all masterclass:* channels.
     * Useful for audit logging / debugging.
     */
    @Bean
    public PatternTopic patternTopic() {
        return new PatternTopic("masterclass:*");
    }

    /**
     * Adapter bridges Redis MessageListener to EventSubscriber.onMessage().
     * "onMessage" maps to EventSubscriber.onMessage(String message, String channel).
     */
    @Bean
    public MessageListenerAdapter eventListenerAdapter(EventSubscriber subscriber) {
        return new MessageListenerAdapter(subscriber, "onMessage");
    }

    /**
     * Container holds the persistent SUBSCRIBE connection.
     * Spring manages its lifecycle (start/stop on context events).
     */
    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory factory,
            MessageListenerAdapter eventListenerAdapter,
            ChannelTopic eventChannel) {

        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener(eventListenerAdapter, eventChannel);
        return container;
    }
}
