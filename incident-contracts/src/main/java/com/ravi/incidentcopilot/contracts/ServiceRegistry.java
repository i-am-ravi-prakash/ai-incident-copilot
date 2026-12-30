package com.ravi.incidentcopilot.contracts;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;

public final class ServiceRegistry {
    public static final String NAME = "[a-zA-Z0-9][a-zA-Z0-9._-]{0,79}";
    /** Public scope metadata only. Provider routing and credentials stay at the gateway. */
    public record Target(String service, String environment, String revision,
                         boolean deployed, String binding, boolean diagnostics,
                         @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_DEFAULT)
                         boolean metrics) {
        public Target(String service,String environment,String revision,boolean deployed,String binding,boolean diagnostics) {
            this(service,environment,revision,deployed,binding,diagnostics,false);
        }
        public Target {
            if (!service.matches(NAME) || !environment.matches(NAME) || !revision.matches(NAME)
                    || binding == null || !binding.matches("[a-zA-Z0-9-]{1,80}"))
                throw new IllegalArgumentException("Invalid evidence scope");
        }
        public String key() { return service + "/" + environment; }
    }
    private final Map<String,Target> targets = new LinkedHashMap<>();
    public ServiceRegistry(ObjectMapper json, String config) throws IOException {
        var reader = json.readerFor(Target[].class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        Target[] entries = reader.readValue(config);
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
