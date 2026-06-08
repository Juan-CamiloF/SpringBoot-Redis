package com.proyecto.redis.models;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;

@RedisHash(value = "userEntity", timeToLive = 600)
@Data
public class UserEntity {

    @Id
    private String id;

    private String name;

    private String email;

}
