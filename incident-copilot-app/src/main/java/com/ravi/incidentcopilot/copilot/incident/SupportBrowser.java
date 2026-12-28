package com.ravi.incidentcopilot.copilot.incident;

import com.ravi.incidentcopilot.copilot.knowledge.KnowledgeStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import java.security.Principal;

@Controller
class SupportBrowser {
    private final KnowledgeStore knowledge;
    private final com.ravi.incidentcopilot.contracts.ServiceRegistry registry;
    private final JdbcTemplate db;

    SupportBrowser(KnowledgeStore knowledge, JdbcTemplate db,com.ravi.incidentcopilot.contracts.ServiceRegistry registry) {
        this.registry=registry;
        this.knowledge = knowledge;
        this.db = db;
    }

    @GetMapping("/ui/knowledge")
    String knowledge(@RequestParam(defaultValue = "") String query, @RequestParam(defaultValue="") String scope,
                     @RequestParam(required = false) UUID job, Model model, HttpServletRequest request) {
        if (query.length() > 500) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Query too long");
        }
        model.addAttribute("query", query);
        model.addAttribute("targets",registry.all());
        model.addAttribute("scope",scope);
        model.addAttribute("formKey", UUID.randomUUID());
        model.addAttribute("operator", request.isUserInRole("OPERATOR"));
        if (!query.isBlank()) {
            var target=registry.all().stream().filter(v->v.key().equals(scope)).findFirst().orElseThrow(
                    ()->new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST));
            model.addAttribute("hits", knowledge.search(query,false,target.service(),target.environment()));
        }
        if (job != null) {
            model.addAttribute("job", knowledge.job(job));
        }
        return "knowledge";
    }

    @PostMapping("/ui/knowledge")
    String ingest(@Valid @ModelAttribute KnowledgeStore.Input document, @RequestParam UUID key, Principal principal) {
        return "redirect:/ui/knowledge?job=" + knowledge.enqueue(document, principal.getName(), key.toString());
    }

    @GetMapping("/ui/knowledge/documents/{id}/{version}")
    String version(@PathVariable UUID id, @PathVariable UUID version, Model model) {
        model.addAttribute("source", knowledge.version(id, version));
        return "source";
    }

    @GetMapping("/ui/evaluations")
    String evaluations(Model model) {
        model.addAttribute("runs", db.queryForList("""
                SELECT id,state,execution_mode,created_at,result::text FROM evaluation_runs
                ORDER BY created_at DESC LIMIT 20
                """));
        return "evaluations";
    }
}
