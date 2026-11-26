package com.ravi.incidentcopilot.contracts;

import java.time.Instant;
import java.util.UUID;

public record EventEnvelope<T>(UUID eventId, String eventType, int schemaVersion, Instant occurredAt,
        String source, String correlationId, T payload) {}
