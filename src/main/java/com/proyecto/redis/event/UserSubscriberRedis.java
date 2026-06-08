package com.proyecto.redis.event;

import com.proyecto.redis.models.UserEvent;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class UserSubscriberRedis {

    public void receiveMessage(Object message) {
        log.info("[PUB/SUB] Message receive= {}, type = {}", message, message.getClass());
    }

}
