package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LocalReportTest {
    @Test void constrainsOnlyTheCurrentRun() throws Exception {
        var mapper=new ObjectMapper();
        var template=(ObjectNode)mapper.readTree(getClass().getResourceAsStream("/prompts/report-schema-v1.json"));
        String id=UUID.randomUUID().toString();
        var schema=LocalReport.schema(template,List.of(id));
        String path="/properties/observations/items/properties/evidenceIds/items";
        assertEquals(id,schema.at(path+"/enum/0").asText());
        assertFalse(schema.toString().contains("\"format\":\"uuid\""));
        assertEquals("uuid",template.at(path+"/format").asText());
        assertThrows(IllegalArgumentException.class,()->LocalReport.schema(template,List.of()));
    }
}
