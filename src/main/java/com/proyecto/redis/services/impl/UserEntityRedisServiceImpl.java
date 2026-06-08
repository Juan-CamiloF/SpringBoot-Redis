package com.proyecto.redis.services.impl;

import com.proyecto.redis.event.UserPublisherRedis;
import com.proyecto.redis.event.UserStreamPublisherRedis;
import com.proyecto.redis.models.UserDTO;
import com.proyecto.redis.models.UserEntity;
import com.proyecto.redis.models.UserEvent;
import com.proyecto.redis.repository.UserEntityRepository;
import com.proyecto.redis.services.UserRedisService;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Qualifier("entity")
@Slf4j
@AllArgsConstructor
public class UserEntityRedisServiceImpl implements UserRedisService {

    private final UserEntityRepository userEntityRepository;

    private final UserPublisherRedis publisherRedis;

    private final UserStreamPublisherRedis streamPublisherRedis;

    // --------- SET ------------
    @Override
    public UserDTO save(UserDTO userDTO) {
        UserEntity userEntity = new UserEntity();
        String key = UUID.randomUUID().toString();
        userEntity.setId(key);
        userEntity.setName(userDTO.getName());
        userEntity.setEmail(userDTO.getEmail());

        UserEntity entity = userEntityRepository.save(userEntity);
        log.info("Save userEntity:: {}", entity);
        // Pub/Sub
        publisherRedis.publish(new UserEvent(key, "USER_CREATED"));
        userDTO.setId(key);
        // Stream
        streamPublisherRedis.publish(userDTO, "USER_CREATED");
        return userDTO;
    }

    // --------- GET ------------
    @Override
    public Optional<UserDTO> findById(String id) {
        return userEntityRepository.findById(id).map(userEntity -> {
            UserDTO userDTO = new UserDTO();
            userDTO.setId(userEntity.getId());
            userDTO.setName(userEntity.getName());
            userDTO.setEmail(userEntity.getEmail());
            log.info("Get user:: {}", userDTO);
            return userDTO;
        });
    }

    @Override
    public List<UserDTO> findAll() {
        Iterable<UserEntity> entities = userEntityRepository.findAll();
        List<UserDTO> dto = new ArrayList<>();
        entities.forEach(userEntity -> {
            UserDTO userDTO = new UserDTO();
            userDTO.setId(userEntity.getId());
            userDTO.setName(userEntity.getName());
            userDTO.setEmail(userEntity.getEmail());
            dto.add(userDTO);
        });
        return dto;
    }

    // --------- TTL restante ------------
    @Override
    public Duration getTtl(String id) {
        throw new UnsupportedOperationException(
                "TTL doesn't have implementation");
    }

    // --------- DELETE ------------
    @Override
    public void delete(String id) {
        userEntityRepository.deleteById(id);
        UserDTO dto = new UserDTO(id, "", "");
        streamPublisherRedis.publish(dto, "USER_DELETE");
        log.info("Delete user:: {}", id);
    }

    // --------- Renovar TTL ------------
    @Override
    public void renewTtl(String id) {
        throw new UnsupportedOperationException(
                "TTL doesn't have implementation");
    }

    @Override
    public void evictAllUsers() {
        log.info("[CACHE] There isn't cache");
    }

}
