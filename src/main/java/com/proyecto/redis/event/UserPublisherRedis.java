package com.proyecto.redis.event;

import com.proyecto.redis.models.UserEvent;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@AllArgsConstructor
public class UserPublisherRedis {

    private final RedisTemplate<String, Object> redisTemplate;

    public void publish(UserEvent userEvent) {
        log.info("[PUB/SUB] Publish event");
        redisTemplate.convertAndSend("users-channel", userEvent);
    }
}
