package com.ravi.incidentcopilot.contracts;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;

public final class ServiceRegistry {
    public static final String NAME = "[a-zA-Z0-9][a-zA-Z0-9._-]{0,79}";
    public record Target(String service, String environment, String logs, String repository,
                         String root, String revision, boolean deployed) {
        public Target {
            if (!service.matches(NAME) || !environment.matches(NAME)
                    || !Set.of("fixture","loki","datadog").contains(logs)
                    || !repository.matches(NAME + "/" + NAME)
                    || !(root.isEmpty() || root.matches(NAME + "(/" + NAME + ")*"))
                    || ("fixture".equals(logs) ? !revision.matches("fixture-(catalog|notifications)") || deployed
                        : !revision.matches("[a-f0-9]{40}"))) {
                throw new IllegalArgumentException("Invalid service mapping");
            }
        }
        public String key() { return service + "/" + environment; }
    }
    private final Map<String,Target> targets = new LinkedHashMap<>();
    public ServiceRegistry(ObjectMapper json, String config) throws IOException {
        var reader = json.readerFor(Target[].class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        Target[] entries;
        if (config.isBlank()) {
            try (var stream = ServiceRegistry.class.getResourceAsStream("/services.json")) {
                entries = reader.readValue(stream);
            }
        } else entries = reader.readValue(config);
        if (entries.length == 0) throw new IllegalArgumentException("Empty service registry");
        for (var target : entries) {
            if (targets.putIfAbsent(target.key(),target) != null) throw new IllegalArgumentException("Duplicate scope");
        }
    }
    public Target require(String service, String environment) {
        var target = targets.get(service + "/" + environment);
        if (target == null || !target.service().equals(service) || !target.environment().equals(environment))
            throw new IllegalArgumentException("Unregistered service or environment");
        return target;
    }
    public List<Target> all() { return List.copyOf(targets.values()); }
}
