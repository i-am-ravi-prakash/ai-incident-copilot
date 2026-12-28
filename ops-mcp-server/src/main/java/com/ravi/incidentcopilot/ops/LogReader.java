package com.ravi.incidentcopilot.ops;

import com.fasterxml.jackson.databind.JsonNode;
import com.ravi.incidentcopilot.contracts.Redact;
import com.ravi.incidentcopilot.contracts.ServiceRegistry.Target;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class LogReader {
    record Entry(Instant timestamp, String message) {}
    private final ProviderHttp http;
    private final String loki, bearer, datadog, apiKey, appKey;
    LogReader(ProviderHttp http, @Value("${LOKI_URL:}") String loki, @Value("${LOKI_TOKEN:}") String bearer,
              @Value("${DD_URL:https://api.datadoghq.com}") String datadog,
              @Value("${DD_API_KEY:}") String apiKey, @Value("${DD_APP_KEY:}") String appKey) {
        this.http=http;
        this.loki=loki;
        this.bearer=bearer;
        this.datadog=datadog;
        this.apiKey=apiKey;
        this.appKey=appKey;
    }

    private static boolean hasEnvironment(JsonNode tags, String environment) {
        if (!tags.isArray()) return false;
        for (var tag : tags) {
            if (("env:" + environment).equals(tag.textValue())) return true;
        }
        return false;
    }

    List<Entry> read(Target t, Instant from, Instant to, String filter) throws Exception {
        List<Entry> rows = new ArrayList<>();
        switch (t.logs()) {
            case "fixture" -> rows.add(new Entry(to, t.revision().equals("fixture-catalog")
                    ? "ERROR NullPointerException at Catalog.lookup(Catalog.java:3) item is null"
                    : "ERROR TimeoutException at Sender.deliver(Sender.java:3) deadline exceeded"));
            case "loki" -> {
                String labels = "{service=\""+t.service()+"\",environment=\""+t.environment()+"\"}";
                var response = http.read(loki + "/loki/api/v1/query_range?limit=50&direction=backward&query="
                        + URLEncoder.encode(labels, StandardCharsets.UTF_8) + "&start=" + from + "&end=" + to,
                        bearer.isBlank()? Map.of() : Map.of("Authorization","Bearer "+bearer),null);
                if (!response.at("/data/result").isArray()) throw new IllegalStateException();
                for (var stream : response.at("/data/result")) {
                    if (!t.service().equals(stream.at("/stream/service").asText())
                            || !t.environment().equals(stream.at("/stream/environment").asText())) continue;
                    for (var pair : stream.path("values"))
                        rows.add(new Entry(Instant.ofEpochSecond(0, Long.parseLong(pair.get(0).asText())),pair.get(1).asText()));
                }
            }
            case "datadog" -> {
                if (apiKey.isBlank() || appKey.isBlank()) throw new IllegalStateException();
                JsonNode response = http.read(datadog + "/api/v2/logs/events/search",
                        Map.of("DD-API-KEY",apiKey,"DD-APPLICATION-KEY",appKey),
                        Map.of("filter",Map.of("query","service:"+t.service()+" env:"+t.environment(),
                                "from",from.toString(),"to",to.toString()),"page",Map.of("limit",50),"sort","-timestamp"));
                if (!response.path("data").isArray()) throw new IllegalStateException();
                for (var item : response.path("data")) {
                    var data = item.path("attributes");
                    if (!t.service().equals(data.path("service").asText())
                            || !hasEnvironment(data.path("tags"), t.environment())) continue;
                    rows.add(new Entry(Instant.parse(data.path("timestamp").asText()),data.path("message").asText()));
                }
            }
        }
        return rows.stream().filter(e -> !e.timestamp.isBefore(from) && !e.timestamp.isAfter(to))
                .filter(e -> !e.message.isBlank() && e.message.contains(filter))
                .sorted(Comparator.comparing(Entry::timestamp).reversed()).limit(8)
                .map(e -> new Entry(e.timestamp,Redact.text(e.message.substring(0,Math.min(600,e.message.length()))))).toList();
    }
}
