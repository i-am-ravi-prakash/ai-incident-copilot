package com.ravi.incidentcopilot.copilot.incident;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class TestScopes {
    private TestScopes() {}

    public static ServiceRegistry registry() throws IOException {
        try (var input = TestScopes.class.getResourceAsStream("/test-scopes.json")) {
            return new ServiceRegistry(new ObjectMapper(), new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
