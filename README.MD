# Redis + Spring Boot 4

Proyecto implementando los patrones más comunes de Redis en una aplicación Spring Boot 4 con Java 17, cubriendo desde operaciones básicas hasta procesamiento de eventos con garantía de entrega.

---

## Stack

| Tecnología | Versión |
|---|---|
| Java | 17 |
| Spring Boot | 4.0.6 |
| Spring Data Redis | 4.x |
| Jackson | 3.x |
| Lettuce | cliente por defecto |
| Lombok | latest |

---

## Requisitos

- Java 17+
- Docker (para levantar Redis localmente)
- Maven 3.8+

---

## Levantar Redis con Docker

```bash
docker compose up --build -d
```

Verificar que está corriendo:

```bash
docker exec -it redis-local redis-cli ping
# PONG
```

---

## Configuración

```yaml
# application.yml
spring:
  data:
    redis:
      host: localhost
      port: 6379
```

---

## Estructura del proyecto

```
com.proyecto.redis/
├── RedisApplication.java               # @SpringBootApplication + @EnableScheduling
├── config/
│   ├── RedisTemplateConfig.java        # RedisTemplate<String,Object> + StringRedisTemplate
│   ├── RedisCacheConfig.java           # RedisCacheManager + TTLs por caché
│   ├── RedisPubSubConfig.java          # RedisMessageListenerContainer
│   ├── RedisStreamConfig.java          # StreamMessageListenerContainer
│   └── StreamConstants.java            # Constantes del stream
├── controller/
│   └── UserController.java             # REST endpoints
├── event/
│   ├── UserPublisherRedis.java         # Pub/Sub — publisher
│   ├── UserSubscriberRedis.java        # Pub/Sub — subscriber
│   ├── UserStreamPublisherRedis.java   # Stream — producer
│   ├── UserStreamListenerRedis.java    # Stream — consumer con ACK manual
│   └── PendingMessageRecovery.java     # Reintento de mensajes sin ACK (PEL)
├── models/
│   ├── UserDTO.java                    # DTO para RedisTemplate y caché
│   ├── UserEntity.java                 # Entidad @RedisHash
│   ├── UserEvent.java                  # Payload para Pub/Sub
│   └── StreamConstants.java            # Constantes stream:users, consumer group
├── repository/
│   └── UserEntityRepository.java       # CrudRepository para @RedisHash
└── services/
    ├── UserRedisService.java            # Interfaz del servicio
    └── impl/
        ├── UserDTORedisServiceImpl.java     # @Qualifier("dto") — RedisTemplate directo
        └── UserEntityRedisServiceImpl.java  # @Qualifier("entity") — @RedisHash + eventos
```

---

## Funcionalidades implementadas

### 1. SET / GET con TTL — `UserDTORedisServiceImpl`

Operaciones directas sobre Redis usando `RedisTemplate<String, Object>` con expiración automática.

```java
// Guardar con TTL de 10 minutos
redisTemplate.opsForValue().set("userDTO:" + id, userDTO, Duration.ofMinutes(10));

// Leer
Object value = redisTemplate.opsForValue().get("userDTO:" + id);

// Consultar TTL restante
Long seconds = redisTemplate.getExpire("userDTO:" + id, TimeUnit.SECONDS);

// Renovar TTL sin reescribir el valor
redisTemplate.expire("userDTO:" + id, Duration.ofMinutes(10));
```

**Verificar en redis-cli:**
```bash
GET userDTO:<id>
TTL userDTO:<id>
```

---

### 2. Caché declarativa — `@Cacheable`, `@CachePut`, `@CacheEvict`

Spring gestiona la caché automáticamente mediante anotaciones. Sin escribir comandos Redis manualmente.

| Anotación | Comportamiento |
|---|---|
| `@Cacheable` | Lee de caché. Si no existe, ejecuta el método y guarda el resultado |
| `@CachePut` | Siempre ejecuta el método y actualiza la caché con el resultado |
| `@CacheEvict` | Elimina la entrada de caché al ejecutar el método |
| `@Caching` | Combina múltiples anotaciones en un mismo método |

```java
@Cacheable(value = "users", key = "#id")
public Optional<UserDTO> findById(String id) { ... }

@CachePut(value = "users", key = "#result.id")
@CacheEvict(value = "users-list", key = "'all'")
public UserDTO save(UserDTO userDTO) { ... }

@Caching(evict = {
    @CacheEvict(value = "users",      key = "#id"),
    @CacheEvict(value = "users-list", key = "'all'")
})
public void delete(String id) { ... }
```

> **Nota:** Las anotaciones de caché no funcionan en llamadas internas dentro de la misma clase. Spring usa un proxy AOP que solo intercepta llamadas externas.

**Verificar en redis-cli:**
```bash
KEYS users*
KEYS users-list*
```

---

### 3. @RedisHash — `UserEntityRedisServiceImpl`

Persistencia de entidades directamente en Redis sin escribir comandos. Spring Data Redis gestiona el almacenamiento como hash.

```java
@RedisHash(value = "userEntity", timeToLive = 600)
public class UserEntity {
    @Id
    private String id;
    private String name;
    private String email;
}
```

El repositorio extiende `CrudRepository` y provee operaciones CRUD estándar:

```java
public interface UserEntityRepository extends CrudRepository<UserEntity, String> {}
```

**Verificar en redis-cli:**
```bash
HGETALL userEntity:<id>
TTL userEntity:<id>
```

---

### 4. Pub/Sub — `UserPublisherRedis` + `UserSubscriberRedis`

Mensajería en tiempo real. El publisher envía al canal y todos los subscribers conectados reciben el mensaje. Fire-and-forget — sin historial ni garantía de entrega.

```java
// Publicar
redisTemplate.convertAndSend("users-channel", userEvent);

// Recibir — método del subscriber
public void receiveMessage(Object message) {
    log.info("[PUB/SUB] Message receive= {}", message);
}
```

**Cuándo usar Pub/Sub vs Streams:**

| Criterio | Pub/Sub | Streams |
|---|---|---|
| Historial de mensajes | ❌ No | ✅ Sí |
| Garantía de entrega | ❌ No | ✅ Con ACK |
| Subscriber caído | Mensaje perdido | Mensaje en PEL |
| Caso de uso | Notificaciones en tiempo real | Procesamiento de eventos |

**Verificar en redis-cli:**
```bash
# Suscribirse manualmente al canal para ver mensajes
SUBSCRIBE users-channel
```

---

### 5. Redis Streams — producer, consumer group y ACK manual

Procesamiento de eventos con garantía de entrega. Cada mensaje publicado queda en el stream hasta ser confirmado con ACK.

**Constantes del stream:**

```java
public static final String USER_STREAM    = "stream:users";
public static final String CONSUMER_GROUP = "users-processor";
public static final String CONSUMER_NAME  = "consumer-1";
```

**Publicar un evento:**
```java
Map<String, String> body = Map.of(
    "userId",    userDTO.getId(),
    "eventType", eventType,
    "timestamp", Instant.now().toString()
);
stringRedisTemplate.opsForStream().add("stream:users", body);
```

**Consumir con ACK manual:**
```java
@Override
public void onMessage(MapRecord<String, String, String> message) {
    try {
        processEvent(message.getValue());
        // ACK — confirma que el mensaje fue procesado
        stringRedisTemplate.opsForStream().acknowledge(
            "stream:users", "users-processor", message.getId());
    } catch (Exception e) {
        // Sin ACK → el mensaje queda en la PEL para reintento
        log.error("[STREAM] Error → queda en PEL para reintento");
    }
}
```

**Verificar en redis-cli:**
```bash
# Mensajes en el stream
XLEN stream:users
XRANGE stream:users - +

# Estado del consumer group
XINFO GROUPS stream:users
XINFO CONSUMERS stream:users users-processor

# Mensajes pendientes sin ACK (PEL)
XPENDING stream:users users-processor
XPENDING stream:users users-processor - + 10

# ACK manual desde redis-cli
XACK stream:users users-processor <message-id>
```

---

### 6. PEL + Reintentos — `PendingMessageRecovery`

Scheduler que revisa cada 60 segundos los mensajes sin ACK (Pending Entry List) y los reintenta hasta 3 veces. Después del tercer intento fallido los envía a dead-letter.

```
Mensaje sin ACK → queda en PEL
    ↓ (cada 60s)
PendingMessageRecovery detecta mensajes idle > 30s
    ↓
¿retries < 3? → XCLAIM + reintento
¿retries >= 3? → dead-letter (ACK forzado + log de error)
```

**Parámetros configurables:**

| Constante | Valor | Descripción |
|---|---|---|
| `MAX_RETRIES` | 3 | Reintentos antes de dead-letter |
| `MIN_IDLE_MS` | 30.000 ms | Tiempo mínimo sin ACK para reintentar |
| `fixedDelay` | 60.000 ms | Frecuencia del scheduler |

---

## Endpoints disponibles

El controller usa `@Qualifier("entity")` por defecto, que activa `UserEntityRedisServiceImpl` (con `@RedisHash`, Pub/Sub y Streams). Cambia a `@Qualifier("dto")` para usar `UserDTORedisServiceImpl` (con `RedisTemplate` directo y caché declarativa).

| Método | Endpoint | Descripción |
|---|---|---|
| `POST` | `/users` | Crea un usuario. Con `entity`: publica en Pub/Sub y Stream |
| `GET` | `/users/{id}` | Obtiene un usuario por ID |
| `GET` | `/users` | Lista todos los usuarios |
| `GET` | `/users/ttl/{id}` | Consulta el TTL restante (solo `dto`) |
| `DELETE` | `/users/{id}` | Elimina un usuario |
| `PUT` | `/users/{id}` | Renueva el TTL (solo `dto`) |

**Ejemplo de request:**
```bash
curl -X POST http://localhost:8080/users \
  -H "Content-Type: application/json" \
  -d '{"name": "Ana García", "email": "ana@example.com"}'
```

---

## Configuración del serializador

Se usa `GenericJacksonJsonRedisSerializer` con `enableDefaultTyping` para que Redis guarde el tipo de clase junto al JSON, permitiendo deserializar correctamente sin casting manual.

```java
GenericJacksonJsonRedisSerializer valueSerializer =
    GenericJacksonJsonRedisSerializer.builder()
        .enableDefaultTyping(
            BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.proyecto.redis")
                .allowIfSubType(java.util.List.class)
                .allowIfSubType(java.util.Map.class)
                .build())
        .customize(builder -> builder
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES))
        .build();
```

El JSON almacenado en Redis incluye el campo `@class` para la deserialización:
```json
{
  "@class": "com.proyecto.redis.models.UserDTO",
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Ana García",
  "email": "ana@example.com"
}
```

> **Importante:** Si renombras o mueves el paquete `com.proyecto.redis`, los datos existentes en Redis fallarán al deserializarse. Limpia las claves afectadas con `FLUSHDB` antes del cambio.

---

## Comandos útiles de redis-cli

```bash
# Conectarse
redis-cli

# Ver todas las claves
KEYS *

# Limpiar toda la base de datos (solo desarrollo)
FLUSHDB

# Monitorear todos los comandos en tiempo real
MONITOR

# Filtrar comandos del stream
MONITOR | grep -i "xadd\|xack\|xread\|xpending"

# Información general del servidor
INFO server
INFO memory
INFO stats
```
