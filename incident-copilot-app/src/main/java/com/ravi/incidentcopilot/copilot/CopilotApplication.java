package com.ravi.incidentcopilot.copilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CopilotApplication {
    @Bean
    ServiceRegistry registry(ObjectMapper json,
            @Value("${OPS_MCP_URL:}") String url,
            @Value("${OPS_MCP_TOKEN:}") String token)
            throws IOException, InterruptedException {
        if (url.isBlank() || token.length()<32)
            throw new IllegalStateException("Configure OPS_MCP_URL and OPS_MCP_TOKEN");
        var request = HttpRequest.newBuilder(URI.create(url+"/api/v1/scopes"))
                .header("Authorization","Bearer "+token).timeout(Duration.ofSeconds(5)).build();
        try (var client = HttpClient.newHttpClient()) {
            for (int attempt=0; attempt<30; attempt++) {
                HttpResponse<String> response;
                try {
                    response = client.send(request,HttpResponse.BodyHandlers.ofString());
                } catch (IOException offline) {
                    if (attempt==29) throw offline;
                    Thread.sleep(2000);
                    continue;
                }
                if (response.statusCode()!=200) throw new IllegalStateException("Gateway scope discovery refused");
                return new ServiceRegistry(json,response.body());
            }
        }
        throw new IllegalStateException("Gateway unavailable");
    }

    public static void main(String[] args) {
        SpringApplication.run(CopilotApplication.class, args);
    }
}
