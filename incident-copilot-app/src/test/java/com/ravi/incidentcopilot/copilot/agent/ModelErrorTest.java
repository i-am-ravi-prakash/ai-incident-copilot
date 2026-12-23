package com.ravi.incidentcopilot.copilot.agent;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ModelErrorTest {
    @Test
    void classifyTransportFailuresWithoutExposingPayloads() {
        assertThat(AgentWorker.modelError(new RuntimeException(new SocketTimeoutException("private"))))
                .isEqualTo("MODEL_TIMEOUT");
        assertThat(AgentWorker.modelError(new ConnectException("private"))).isEqualTo("MODEL_UNREACHABLE");
        assertThat(AgentWorker.modelError(new IllegalStateException("private"))).isEqualTo("MODEL_REQUEST_FAILED");
    }
}
