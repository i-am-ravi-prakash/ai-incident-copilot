package com.ravi.incidentcopilot.copilot.remediation;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class RecoveryWorkerTest {
    @Test
    void requiresFreshProgressAndTargetedImprovement() {
        Instant start = Instant.parse("2026-11-25T10:00:00Z");
        var baseline = new RecoveryWorker.Sample(start.minusSeconds(1), 0, 12, 22, true);
        var first = new RecoveryWorker.Sample(start, 1, 0, 20, true);
        var middle = new RecoveryWorker.Sample(start.plusSeconds(5), 4, 0, 15, true);
        var last = new RecoveryWorker.Sample(start.plusSeconds(10), 12, 0, 7, true);
        assertThat(RecoveryWorker.passes(baseline, List.of(first, middle, last))).isTrue();
        assertThat(RecoveryWorker.passes(baseline, List.of(first, first, first))).isFalse();
        assertThat(RecoveryWorker.passes(baseline, List.of(first, middle,
                new RecoveryWorker.Sample(start.plusSeconds(10), 12, 1, 7, true)))).isFalse();
        assertThat(RecoveryWorker.passes(baseline, List.of(first, middle,
                new RecoveryWorker.Sample(start.plusSeconds(10), 12, 0, 7, false)))).isFalse();
        assertThat(RecoveryWorker.passes(baseline, List.of(first, middle,
                new RecoveryWorker.Sample(start.plusSeconds(10), 12, 0, 22, true)))).isFalse();
    }
}
