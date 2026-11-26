package com.ravi.incidentcopilot.simulator;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.Map;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class KafkaLag implements HealthIndicator {
    private final Admin admin;

    KafkaLag(@Value("${KAFKA_BOOTSTRAP_SERVERS:127.0.0.1:9092}") String bootstrap) {
        admin = Admin.create(Map.of("bootstrap.servers", bootstrap, "default.api.timeout.ms", 2000,
                "request.timeout.ms", 1500));
    }

    record PartitionLag(int partition, Long committedOffset, long endOffset, Long lag) {}

    List<PartitionLag> read() {
        try {
            var offsets = admin.listConsumerGroupOffsets(GROUP).partitionsToOffsetAndMetadata();
            var description = admin.describeTopics(List.of(PAYMENT_TOPIC)).allTopicNames().get(2, TimeUnit.SECONDS);
            var partitions = description.get(PAYMENT_TOPIC).partitions().stream().map(partition ->
                    new TopicPartition(PAYMENT_TOPIC, partition.partition())).toList();
            var latest = admin.listOffsets(partitions.stream().collect(Collectors.toMap(p -> p,
                    p -> OffsetSpec.latest()))).all().get(2, TimeUnit.SECONDS);
            var committed = offsets.get(2, TimeUnit.SECONDS);
            return partitions.stream().map(partition -> {
                var current = committed.get(partition);
                long end = latest.get(partition).offset();
                return new PartitionLag(partition.partition(), current == null ? null : current.offset(), end,
                        current == null ? null : Math.max(0, end - current.offset()));
            }).toList();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException unavailable) {
            throw unavailable();
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Kafka offsets unavailable");
    }

    @Override
    public Health health() {
        try {
            var cluster = admin.describeCluster().clusterId().get(1, TimeUnit.SECONDS);
            return cluster == null ? Health.down().build() : Health.up().build();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Health.down().build();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException unavailable) {
            return Health.down().build();
        }
    }

    @PreDestroy
    void close() {
        admin.close(Duration.ofSeconds(2));
    }
}
