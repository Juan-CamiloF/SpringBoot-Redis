package com.proyecto.redis.event;

import com.proyecto.redis.models.StreamConstants;
import com.proyecto.redis.models.UserDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserStreamPublisherRedis {

    private final StringRedisTemplate redisTemplate;

    public void publish(UserDTO userDTO, String eventType) {

        Map<String, String> body = Map.of(
                "userId", userDTO.getId(),
                "name", userDTO.getName(),
                "email", userDTO.getEmail(),
                "eventType", eventType,
                "timestamp", Instant.now().toString()
        );

        RecordId recordId = redisTemplate.opsForStream().add(StreamConstants.USER_STREAM, body);

        log.info("[STREAM] Publish {} , id={}", eventType, recordId);
    }
}
