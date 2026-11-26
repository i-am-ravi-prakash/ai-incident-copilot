package com.ravi.incidentcopilot.contracts;

import java.time.Instant;
import java.util.UUID;

public final class SimulatorContract {
    private SimulatorContract() {}

    public static final String PAYMENT_TOPIC = "payments.requested.v1";
    public static final String PAYMENT_DLT = "payments.requested.dlt.v1";
    public static final String GROUP = "payment-workers-v1";
    public static final String ALERTS = "ops.alerts.v1";

    public record Payment(UUID id, int amountCents, int schemaVersion) {}
    public record Alert(String service, String environment, String severity, String summary,
            Instant windowStart, Instant windowEnd) {}

    public enum Action { RESTORE_DB_POOL, RESTORE_GATEWAY }
    public record Operation(UUID id, Action action, long expectedRevision, String hash) {}

    public static String operationHash(Operation request) {
        return hash(request.id() + "\n" + request.action() + "\n" + request.expectedRevision());
    }

    public static String hash(String canonical) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
