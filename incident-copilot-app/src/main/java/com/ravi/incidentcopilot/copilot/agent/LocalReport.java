package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;

/** Limit constrained decoding to evidence that was actually shown in this turn.
 * The normal server-side report and citation validators still run afterwards. */
final class LocalReport {
    static ObjectNode schema(ObjectNode original,List<String> ids) {
        if (ids.isEmpty()) throw new IllegalArgumentException("No evidence");
        ObjectNode copy=original.deepCopy();
        copy.remove("$schema");
        bind(copy,ids);
        return copy;
    }

    private static void bind(JsonNode node,List<String> ids) {
        if (node instanceof ObjectNode object) {
            if ("uuid".equals(node.path("format").asText())) {
                object.remove("format");
                ids.forEach(object.putArray("enum")::add);
                return;
            }
            if ("array".equals(node.path("type").asText())) {
                object.put("maxItems",Math.min(3,node.path("maxItems").asInt(3)));
            }
        }
        node.forEach(child -> bind(child,ids));
    }
}
