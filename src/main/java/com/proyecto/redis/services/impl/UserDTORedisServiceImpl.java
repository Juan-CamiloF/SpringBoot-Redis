package com.proyecto.redis.services.impl;

import com.proyecto.redis.models.UserDTO;
import com.proyecto.redis.services.UserRedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Qualifier("dto")
@Slf4j
@RequiredArgsConstructor
public class UserDTORedisServiceImpl implements UserRedisService {

    private static final String PREFIX = "userDTO:";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final RedisTemplate<String, Object> redisTemplate;

    // --------- SET ------------

    // --------- @CachePut ------------
    // SIEMPRE ejecuta el método Y actualiza la caché con el resultado.
    // Se usa en create/update para mantener la caché sincronizada.
    @Override
    @CachePut(value = "users", key = "#result.id")
    @CacheEvict(value = "users-list", key = "'all'")  // invalida la lista
    public UserDTO save(UserDTO userDTO) {
        userDTO.setId(UUID.randomUUID().toString());
        String key = PREFIX + userDTO.getId();
        log.info("Save user:: {}", userDTO);
        redisTemplate.opsForValue().set(key, userDTO, TTL);
        return userDTO;
    }

    // --------- GET ------------

    // --------- @Cacheable ------------
    // Busca en Redis primero. Si existe -> retorna sin tocar redis.
    // Si no existe -> ejecuta el método y guarda el resultado.
    @Override
    @Cacheable(value = "users", key = "#id")
    public Optional<UserDTO> findById(String id) {
        Object value = redisTemplate.opsForValue().get(PREFIX + id);
        if (value == null) return Optional.empty();
        log.info("Get user:: {}", value);
        return Optional.of((UserDTO) value);
    }

    // --------- GET ------------

    // --------- @Cacheable con condicion ------------
    // Solo cachea si el resultado tiene id distinto de null.
    // 'unless' evalúa el resultado DESPUÉS de ejecutar el método.
    @Override
    @Cacheable(
            value = "users-list",
            key = "'all'",          // clave fija para la lista completa
            unless = "#result.isEmpty()"
    )
    public List<UserDTO> findAll() {

        log.info("Search all users");
        Set<String> keys =
                redisTemplate.keys("userDTO:*");

        if (keys == null || keys.isEmpty()) {
            return List.of();
        }

        return redisTemplate.opsForValue()
                .multiGet(keys)
                .stream()
                .filter(Objects::nonNull)
                .map(UserDTO.class::cast)
                .collect(Collectors.toList());
    }

    // --------- TTL restante ------------
    @Override
    public Duration getTtl(String id) {
        Long seconds = redisTemplate.getExpire(PREFIX + id, TimeUnit.SECONDS);
        log.info("Get ttl:: {}", seconds);
        return seconds != null ? Duration.ofSeconds(seconds) : null;
    }

    // --------- DELETE ------------

    // Elimina la entrada de Redis cuando se borra el recurso.
    @Override
    @Caching(evict = {
            @CacheEvict(value = "users", key = "#id"),
            @CacheEvict(value = "users-list", key = "'all'")
    })
    public void delete(String id) {
        redisTemplate.delete(PREFIX + id);
        log.info("Delete user:: {}", id);
    }

    // --------- Renovar TTL ------------
    @Override
    public void renewTtl(String id) {
        redisTemplate.expire(PREFIX + id, TTL);
        log.info("Renew ttl:: {}", id);
    }

    // --------- Limpiar cache completa ------------
    // allEntries=true elimina TODAS las entradas de esa caché.
    @CacheEvict(value = "users", allEntries = true)
    public void evictAllUsers() {
        log.info("[CACHE] Invalided all cache");
    }
}
