package com.proyecto.redis.config;

import com.proyecto.redis.event.UserStreamListenerRedis;
import com.proyecto.redis.models.StreamConstants;
import io.lettuce.core.RedisBusyException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

import java.time.Duration;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class RedisStreamConfig {

    private final RedisConnectionFactory connectionFactory;

    private final UserStreamListenerRedis streamListenerRedis;

    @Bean
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>> streamMessageListenerContainer(StringRedisTemplate stringRedisTemplate) {

        // 1. Crear el stream + consumer group si no existen
        initConsumerGroup(stringRedisTemplate);

        // 2. Configurar el container (poll cada 100ms)
        StreamMessageListenerContainer.StreamMessageListenerContainerOptions<String, MapRecord<String, String, String>> options
                = StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                .builder()
                .pollTimeout(Duration.ofMillis(100))
                .build();


        StreamMessageListenerContainer<String, MapRecord<String, String, String>> container =
                StreamMessageListenerContainer.create(connectionFactory, options);

        // 3. Suscribe al consumer group ack manul
        // receive() -> se hace el ack dentro del listener
        // receiveAutoAck() -> ack automatico antes de llamar al listener
        container.receive(
                Consumer.from(StreamConstants.CONSUMER_GROUP, StreamConstants.CONSUMER_NAME),
                StreamOffset.create(StreamConstants.USER_STREAM, ReadOffset.lastConsumed()),
                streamListenerRedis);

        container.start();
        return container;
    }

    private void initConsumerGroup(StringRedisTemplate stringRedisTemplate) {
        try {

            stringRedisTemplate.opsForStream()
                    .createGroup(StreamConstants.USER_STREAM, ReadOffset.from("0"), StreamConstants.CONSUMER_GROUP);

            log.info("[STREAM] Consumer group {} create", StreamConstants.CONSUMER_GROUP);

        } catch (RedisSystemException e) {
            if (e.getCause() != null && e.getCause().toString().contains("BUSYGROUP")) {
                log.info("[STREAM] Consumer group exists");
            } else {
                throw e;
            }
        }
    }
}

