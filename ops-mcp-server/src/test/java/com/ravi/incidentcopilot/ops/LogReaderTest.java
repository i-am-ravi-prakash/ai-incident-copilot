package com.ravi.incidentcopilot.ops;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry.Target;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;


class LogReaderTest {
    @Test void enforcesTimeAndScopeAndRedacts() throws Exception {
        var t=new Target("search","prod","loki","example/search","src","a".repeat(40),true);
        var response=new ObjectMapper().readTree("""
          {"data":{"result":[{"stream":{"service":"search","environment":"prod"},
            "values":[["1000000000","too early"],["3000000000","error token=private"]]},
            {"stream":{"service":"other","environment":"prod"},"values":[["3000000000","wrong service"]]}]}}
          """);
        var http=new ProviderHttp(new ObjectMapper()) {
            @Override com.fasterxml.jackson.databind.JsonNode read(String url,java.util.Map<String,String> headers,Object query) {
                assertThat(url).contains("search","prod");
                return response;
            }
        };
        var logs=new LogReader(http,"https://logs","","","","");
        var rows=logs.read(t,Instant.ofEpochSecond(2),Instant.ofEpochSecond(5),"");
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().message()).isEqualTo("error token=[redacted]");
    }
    @Test void datadogRequiresExactTagsAndService() throws Exception {
        var target = new Target("search","prod","datadog","example/search","src","a".repeat(40),true);
        var json = new ObjectMapper();
        var response = json.readTree("""
            {"data":[
              {"attributes":{"service":"search","tags":["env:production"]}},
              {"attributes":{"service":"search","tags":{"forged":"env:prod"}}},
              {"attributes":{"service":"other","tags":["env:prod"]}},
              {"attributes":{"service":"search","tags":["env:prod"],"message":"error","timestamp":"2026-01-01T00:00:01Z"}}
            ]}
            """);
        var http = new ProviderHttp(json) {
            @Override com.fasterxml.jackson.databind.JsonNode read(String url,java.util.Map<String,String> headers,Object query) {
                assertThat(url).endsWith("/api/v2/logs/events/search");
                assertThat(headers).containsKeys("DD-API-KEY","DD-APPLICATION-KEY");
                assertThat(json.valueToTree(query).at("/filter/query").asText()).isEqualTo("service:search env:prod");
                return response;
            }
        };
        var start = Instant.parse("2026-01-01T00:00:00Z");
        var logs = new LogReader(http,"","","https://logs","test","test");
        assertThat(logs.read(target,start,start.plusSeconds(5),"err"))
                .containsExactly(new LogReader.Entry(start.plusSeconds(1),"error"));
    }
}
