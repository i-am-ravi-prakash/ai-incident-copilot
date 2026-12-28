package com.ravi.incidentcopilot.copilot.knowledge;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/knowledge")
class KnowledgeEndpoints {
    private final KnowledgeStore knowledge;

    KnowledgeEndpoints(KnowledgeStore knowledge) {
        this.knowledge = knowledge;
    }

    record Search(@NotBlank @Size(max = 500) String query, @NotBlank String service, @NotBlank String environment, boolean semanticOnly, KnowledgeStore.Strategy strategy) {}

    @PostMapping("/ingestions")
    ResponseEntity<Map<String, UUID>> ingest(@Valid @RequestBody KnowledgeStore.Input input,
            @RequestHeader("Idempotency-Key") String key, Principal principal) {
        UUID job = knowledge.enqueue(input, principal.getName(), key);
        return ResponseEntity.accepted().location(URI.create("/api/v1/knowledge/ingestions/" + job))
                .body(Map.of("jobId", job));
    }

    @GetMapping("/ingestions/{id}")
    Map<String, Object> job(@PathVariable UUID id) {
        return knowledge.job(id);
    }

    @PostMapping("/search")
    List<KnowledgeStore.SearchHit> search(@Valid @RequestBody Search request) {
        if (request.strategy() != null) {
            if (request.semanticOnly()) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Specify only one retrieval option");
            }
            return knowledge.search(request.query(), request.strategy(),request.service(),request.environment());
        }
        return knowledge.search(request.query(), request.semanticOnly(),request.service(),request.environment());
    }

    @GetMapping("/documents/{document}/versions/{version}")
    Map<String, Object> version(@PathVariable UUID document, @PathVariable UUID version) {
        return knowledge.version(document, version);
    }
}
