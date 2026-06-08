package com.proyecto.redis.config;

import com.proyecto.redis.event.UserSubscriberRedis;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@Configuration
public class RedisPubSubConfig {

    @Bean
    public RedisMessageListenerContainer container(RedisConnectionFactory connectionFactory, MessageListenerAdapter listenerAdapter) {
        RedisMessageListenerContainer redisMessageListenerContainer = new RedisMessageListenerContainer();

        redisMessageListenerContainer.setConnectionFactory(connectionFactory);

        redisMessageListenerContainer.addMessageListener(listenerAdapter, new PatternTopic("users-channel"));

        return redisMessageListenerContainer;
    }

    @Bean
    public MessageListenerAdapter listenerAdapter(UserSubscriberRedis subscriberRedis) {

        MessageListenerAdapter adapter = new MessageListenerAdapter(
                subscriberRedis, "receiveMessage");
        GenericJacksonJsonRedisSerializer valueSerializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(
                        BasicPolymorphicTypeValidator.builder()
                                .allowIfSubType("com.proyecto.redis")   // tu paquete base
                                .allowIfSubType(java.util.List.class)
                                .allowIfSubType(java.util.Map.class).build())
                .customize(builder -> builder.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)).build();

        adapter.setSerializer(valueSerializer);

        return adapter;
    }

    @Bean
    public UserSubscriberRedis subscriberRedis() {
        return new UserSubscriberRedis();
    }

}
