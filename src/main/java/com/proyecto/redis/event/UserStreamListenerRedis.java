package com.proyecto.redis.event;

import com.proyecto.redis.models.StreamConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserStreamListenerRedis implements StreamListener<String, MapRecord<String, String, String>> {

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        String messageId = message.getId().getValue();
        Map<String, String> body = message.getValue();

        log.info("[STREAM] Receive id={} , eventType={}, userId={}",
                messageId, body.get("eventType"), body.get("userId"));

        try {
            processEvent(body);

            stringRedisTemplate.opsForStream().acknowledge(StreamConstants.USER_STREAM, StreamConstants.CONSUMER_GROUP, message.getId());

            log.info("[STREAM] ACK send for id={}", messageId);
        } catch (Exception e) {
            log.error("[STREAM] Error -> id {}", messageId, e);
        }

    }

    public void processEvent(Map<String, String> body) {
        String eventType = body.get("eventType");
        String userId = body.get("userId");

        switch (eventType) {
            case "USER_CREATED" -> log.info("[STREAM] USER_CREATED -> userId={}, name={}", userId, body.get("name"));
            case "USER_DELETED" -> log.info("[STREAM] USER_DELETE -> userId={}", userId);
            default -> log.warn("[STREAM] Unknow eventType");
        }
    }
}
