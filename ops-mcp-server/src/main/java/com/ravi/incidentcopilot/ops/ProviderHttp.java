package com.ravi.incidentcopilot.ops;

import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class ProviderHttp {
    private final ObjectMapper json;
    ProviderHttp(ObjectMapper json) { this.json = json; }
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    JsonNode read(String url, Map<String,String> headers, Object query) throws IOException, InterruptedException {
        URI uri = URI.create(url);
        if (!"https".equals(uri.getScheme()) && !("http".equals(uri.getScheme())
                && java.util.Set.of("localhost","127.0.0.1","host.docker.internal","loki").contains(uri.getHost())))
            throw new IllegalArgumentException("Provider requires HTTPS");
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(4));
        headers.forEach(request::header);
        if (query != null) request.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(query)));
        var response = client.send(request.build(),HttpResponse.BodyHandlers.ofInputStream());
        try (var stream = response.body()) {
            if (response.statusCode()!=200) throw new IOException("Provider unavailable");
            byte[] bytes = stream.readNBytes(1_048_577);
            if (bytes.length>1_048_576) throw new IOException("Response too large");
            return json.readTree(bytes);
        }
    }
}
