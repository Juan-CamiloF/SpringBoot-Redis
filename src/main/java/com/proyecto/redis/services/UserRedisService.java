package com.proyecto.redis.services;

import com.proyecto.redis.models.UserDTO;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

public interface UserRedisService {

    UserDTO save(UserDTO userDTO);

    Optional<UserDTO> findById(String id);

    List<UserDTO> findAll();

    Duration getTtl(String id);

    void delete (String id);

    void renewTtl(String id);

    void evictAllUsers();

}
