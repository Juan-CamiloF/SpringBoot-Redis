package com.proyecto.redis.event;

import com.proyecto.redis.models.StreamConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.data.redis.connection.stream.MapRecord;

import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j
public class PendingMessageRecovery {

    private final StringRedisTemplate stringRedisTemplate;

    private final UserStreamListenerRedis userStreamListenerRedis;

    // Maximo reintentos antes de enviar a dead-letter
    private static final int MAX_RETRIES = 3;

    // Reintentar mensaje que lleven mas de 30s sin ACK
    private static final long MIN_IDLE_MS = 30_000;


    // Ejecutar cada 60 segundos
    @Scheduled(fixedDelay = 60_000)
    public void recoveryPendingMessage() {
        try {
            PendingMessagesSummary summary = stringRedisTemplate
                    .opsForStream()
                    .pending(StreamConstants.USER_STREAM, StreamConstants.CONSUMER_GROUP);

            if (summary == null || summary.getTotalPendingMessages() == 0) {
                return;
            }

            log.warn("[PEL] {} mensajes sin ACK", summary.getTotalPendingMessages());

            // Obtener el detalle de los mensajes pendientes

            PendingMessages pendingMessages = stringRedisTemplate.opsForStream().pending(
                    StreamConstants.USER_STREAM, Consumer.from(StreamConstants.CONSUMER_GROUP, StreamConstants.CONSUMER_NAME), Range.unbounded(), 100L
            );

            pendingMessages.forEach(this::processPendingMessage);
        } catch (Exception e) {
            log.error("[PEL] Erro in recovery", e);
        }
    }

    private void processPendingMessage(PendingMessage msg) {

        long idleMs = msg.getElapsedTimeSinceLastDelivery().toMillis();
        long retries = msg.getTotalDeliveryCount();

        // Mensaje reciente espera mas tiempo
        if (idleMs < MIN_IDLE_MS) return;

        if (retries >= MAX_RETRIES) {
            log.error("[PEL] id={} retries {} -> dead letter", msg.getIdAsString(), MAX_RETRIES);
            sendToDeadLetter(msg.getId());
            return;
        }

        var claimed = stringRedisTemplate.opsForStream().claim(
                StreamConstants.USER_STREAM, StreamConstants.CONSUMER_GROUP, StreamConstants.CONSUMER_NAME, Duration.ofMillis(MIN_IDLE_MS), msg.getId()
        );

        claimed.forEach(record -> {
            log.warn("[PEL] Reintentando id {}  {}/{}", record.getId(), retries + 1, MAX_RETRIES);
            try {
                userStreamListenerRedis.onMessage((MapRecord) record);
            } catch (Exception e) {
                log.error("[PEL] Failed retry {}", record.getId(), e);
            }
        });

    }

    private void sendToDeadLetter(RecordId id) {
        stringRedisTemplate.opsForStream().acknowledge(StreamConstants.USER_STREAM, StreamConstants.CONSUMER_GROUP, id);
        log.error("[DLQ] Message {}", id);
    }

}
