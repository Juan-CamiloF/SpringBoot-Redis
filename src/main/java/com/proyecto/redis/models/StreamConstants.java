package com.proyecto.redis.models;

public class StreamConstants {

    // Nombre del stream en Redis
    public static final String USER_STREAM = "stream:users";

    // Nombre del consumer group — agrupa a todos los consumers
    public static final String CONSUMER_GROUP = "users-processor";

    // Nombre del consumer — en producción usa el hostname del pod
    public static final String CONSUMER_NAME = "consumer-1";
}
