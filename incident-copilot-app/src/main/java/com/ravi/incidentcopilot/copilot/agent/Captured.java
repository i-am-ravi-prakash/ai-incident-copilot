package com.ravi.incidentcopilot.copilot.agent;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

record Captured(UUID id, JsonNode data) {}
