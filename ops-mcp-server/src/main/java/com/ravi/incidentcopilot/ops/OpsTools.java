package com.ravi.incidentcopilot.ops;

import static io.modelcontextprotocol.spec.McpSchema.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.InvestigationTool;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import io.modelcontextprotocol.server.McpServerFeatures.SyncPromptSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpsTools {
    private final ServiceRegistry registry;
    private final SourceReader source;
    private final LogReader logs;
    private final ObjectMapper json;

    OpsTools(ServiceRegistry registry, SourceReader source, LogReader logs, ObjectMapper json) {
        this.registry=registry;
        this.source=source;
        this.logs=logs;
        this.json=json;
    }

    @Bean
    List<SyncToolSpecification> operationalTools() {
        return java.util.Arrays.stream(InvestigationTool.values()).map(this::tool).toList();
    }

    private SyncToolSpecification tool(InvestigationTool tool) {
        var fields=tool.fields();
        var required=new java.util.ArrayList<>(List.of("service","environment","from","to","revision","repository","root","logs","deployed"));
        for (String key:required) fields.put(key,Map.of("type",key.equals("deployed")?"boolean":"string"));
        if(tool.required) required.add("query");
        var schema=new JsonSchema("object",fields,required,false,null,null);
        return SyncToolSpecification.builder().tool(Tool.builder().name(tool.name())
                .description(tool.description).inputSchema(schema).build())
                .callHandler((exchange, request) -> invoke(tool,request.arguments())).build();
    }

    private CallToolResult invoke(InvestigationTool tool, Map<String,Object> args) {
        try {
            var target=registry.require((String)args.get("service"),(String)args.get("environment"));
            var input=new java.util.HashMap<>(args);
            Map<String,Object> mapping=json.convertValue(target,new com.fasterxml.jackson.core.type.TypeReference<>() {});
            for(var entry:mapping.entrySet())
                if(!entry.getValue().equals(input.remove(entry.getKey()))) return error("SCOPE_CHANGED");
            Instant from=Instant.parse((String)input.remove("from"));
            Instant to=Instant.parse((String)input.remove("to"));
            if(!from.isBefore(to)||from.plusSeconds(86400).isBefore(to)) return error("INVALID_WINDOW");
            tool.validate(input);
            String query=(String)input.getOrDefault("query","");
            Object values=tool==InvestigationTool.ops_search_logs ? logs.read(target,from,to,query)
                    : source.read(target,tool.name(),query,(int)input.getOrDefault("line",1));
            var result=json.writeValueAsString(Map.of("scope",target,"from",from,"to",to,
                    "origin",target.logs().equals("fixture")?"REPLAY_EVIDENCE":"PROVIDER","values",values));
            if(result.length()>10000) return error("RESULT_TOO_LARGE");
            return new CallToolResult(List.of(new TextContent(result)),false);
        } catch (IllegalArgumentException | NullPointerException | ClassCastException invalid) {
            return error("INVALID_SCOPE_OR_ARGUMENTS");
        } catch (Exception unavailable) {
            if(unavailable instanceof InterruptedException) Thread.currentThread().interrupt();
            return error("SOURCE_UNAVAILABLE");
        }
    }

    private static CallToolResult error(String code) {
        return new CallToolResult(List.of(new TextContent(code)), true);
    }

    @Bean
    List<SyncResourceSpecification> operationalResources() {
        return List.of(resource("topology","Read-only service registry. Scope and revision are fixed by intake."),
            resource("config-reference","Use the registered service and environment within a 24-hour window."));
    }

    private static SyncResourceSpecification resource(String name, String text) {
        String uri = "service://registry/" + name;
        return new SyncResourceSpecification(Resource.builder().name(name).uri(uri).mimeType("text/plain").build(),
                (exchange, request) -> new ReadResourceResult(List.of(new TextResourceContents(uri, "text/plain", text))));
    }

    @Bean
    List<SyncPromptSpecification> operationalPrompts() {
        var prompt = new Prompt("investigate-incident", "Investigate using read-only evidence",
                List.of(new PromptArgument("summary", "Incident summary", true),
                        new PromptArgument("from", "Window start in UTC", true),
                        new PromptArgument("to", "Window end in UTC", true)));
        return List.of(new SyncPromptSpecification(prompt, (exchange, request) -> {
            var args = request.arguments();
            Object summary = args.get("summary");
            Instant from = Instant.parse((String) args.get("from"));
            Instant to = Instant.parse((String) args.get("to"));
            if (!(summary instanceof String text) || text.isBlank() || text.length() > 500
                    || args.size() != 3 || !from.isBefore(to) || from.plusSeconds(86400).isBefore(to)) {
                throw new IllegalArgumentException("Invalid incident prompt arguments");
            }
            var message = new PromptMessage(Role.USER,
                    new TextContent("Check the affected service between " + from + " and " + to + ". Incident: " + text));
            return new GetPromptResult("Read-only service investigation", List.of(message));
        }));
    }
}
