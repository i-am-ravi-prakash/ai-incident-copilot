package com.ravi.incidentcopilot.copilot.remediation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String actor;
    private String operation;

    @Column(name = "aggregate_id")
    private UUID aggregateId;

    private String outcome;

    @Column(name = "trace_id")
    private String traceId;

    protected AuditEvent() {}

    AuditEvent(String actor, String operation, UUID aggregateId, String traceId) {
        this.actor = actor;
        this.operation = operation;
        this.aggregateId = aggregateId;
        this.outcome = "ACCEPTED";
        this.traceId = traceId;
    }
}
