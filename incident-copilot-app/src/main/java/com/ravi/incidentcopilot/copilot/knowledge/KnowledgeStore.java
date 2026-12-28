package com.ravi.incidentcopilot.copilot.knowledge;

import com.ravi.incidentcopilot.contracts.Redact;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ravi.incidentcopilot.contracts.ServiceRegistry;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KnowledgeStore {
    private static final String SCOPE = """
            FROM document_chunks c JOIN knowledge_versions v ON v.id = c.version_id
            JOIN knowledge_documents d ON d.id = v.document_id AND d.published_version = v.id
            WHERE d.collection_id = ? AND d.service = ? AND d.environment = ?
            """;
    private static final String COLUMNS = """
            SELECT c.id, c.version_id, d.id AS document_id, d.source_key, v.title, c.heading,
                   c.start_offset, c.end_offset, c.chunk_text,
            """;
    private final ServiceRegistry registry;
    private final KnowledgeEmbedding embeddings;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;
    private final String collection;

    KnowledgeStore(KnowledgeEmbedding embeddings, JdbcTemplate db, ObjectMapper json,
            PlatformTransactionManager transactionManager, ServiceRegistry registry) {
        this.registry=registry;
        this.embeddings = embeddings;
        this.db = db;
        this.json = json;
        this.transaction = new TransactionTemplate(transactionManager);
        collection = digest(embeddings.mode + "|" + embeddings.provider + "|" + embeddings.model
                + "|" + embeddings.digest + "|" + embeddings.preprocessing + "|" + KnowledgeEmbedding.DIMENSIONS);
    }

    public record Input(@NotBlank @Pattern(regexp = "[a-z0-9-]{1,80}") String sourceKey,
            @NotBlank @Size(max = 160) String title, @NotBlank @Pattern(regexp = "RUNBOOK|PAST_INCIDENT|TOPOLOGY") String kind,
            @NotBlank @Size(max = 32000) String content, @NotBlank String service, @NotBlank String environment) {}

    private void check(String service,String environment) {
        try { registry.require(service,environment); }
        catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid knowledge scope");
        }
    }

    public UUID enqueue(Input input, String principal, String key) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid idempotency key");
        }
        String checksum = digest(encode(input));
        return transaction.execute(status -> {
            db.query("SELECT pg_advisory_xact_lock(hashtext(?))", row -> {}, "knowledge|" + principal + "|" + key);
            var previous = db.queryForList("""
                    SELECT k.payload_hash,k.job_id,j.collection_id FROM knowledge_requests k
                    JOIN ingestion_jobs j ON j.id=k.job_id WHERE k.principal=? AND k.key=?
                    """, principal, key);
            if (!previous.isEmpty()) {
                var stored = previous.getFirst();
                if (!checksum.equals(stored.get("payload_hash")) || !collection.equals(stored.get("collection_id"))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Key already used for another input or collection");
                }
                return (UUID) stored.get("job_id");
            }
            UUID job = enqueue(input);
            db.update("INSERT INTO knowledge_requests VALUES (?,?,?,?)", principal, key, checksum, job);
            return job;
        });
    }

    public UUID enqueue(Input input) {
        check(input.service(),input.environment());
        String body = encode(new Input(input.sourceKey(), Redact.text(input.title()), input.kind(),
                Redact.text(input.content()), input.service(), input.environment()));
        String checksum = digest(body);
        db.update("""
                INSERT INTO embedding_collections VALUES (?,?,?,?,?,?,?) ON CONFLICT DO NOTHING
                """, collection, embeddings.mode, embeddings.provider, embeddings.model, embeddings.digest,
                KnowledgeEmbedding.DIMENSIONS, embeddings.preprocessing);
        db.update("""
                INSERT INTO ingestion_jobs (id, collection_id, source_key, checksum, input, state)
                VALUES (?, ?, ?, ?, CAST(? AS jsonb), 'QUEUED')
                ON CONFLICT (collection_id, source_key, checksum) DO NOTHING
                """, UUID.randomUUID(), collection, input.sourceKey(), checksum, body);
        return db.queryForObject("""
                SELECT id FROM ingestion_jobs WHERE collection_id = ? AND source_key = ? AND checksum = ?
                """, UUID.class, collection, input.sourceKey(), checksum);
    }

    public Map<String, Object> job(UUID id) {
        return one("""
                SELECT id,source_key,state,attempt,document_id,version_id,error_code,created_at,updated_at
                FROM ingestion_jobs WHERE id = ? AND collection_id = ?
                """, id, collection);
    }

    public Map<String, Object> version(UUID document, UUID version) {
        return one("""
                SELECT d.id AS document_id, d.source_key, d.service, d.environment,
                       v.id AS version_id, v.checksum, v.title, v.kind, v.content
                FROM knowledge_documents d JOIN knowledge_versions v ON d.id = v.document_id
                WHERE d.id = ? AND v.id = ? AND d.collection_id = ?
                """, document, version, collection);
    }

    @Scheduled(fixedDelay = 1000)
    void process() {
        db.update("""
                UPDATE ingestion_jobs SET state='FAILED',error_code='LEASE_EXHAUSTED',updated_at=now()
                WHERE collection_id=? AND state='RUNNING' AND attempt>=2 AND lease_until<now()
                """, collection);
        var jobs = db.query("""
                WITH next AS (
                    SELECT id FROM ingestion_jobs WHERE collection_id=? AND attempt<2
                    AND (state='QUEUED' OR (state='RUNNING' AND lease_until<now()))
                    ORDER BY created_at FOR UPDATE SKIP LOCKED LIMIT 1
                )
                UPDATE ingestion_jobs j SET state='RUNNING',attempt=attempt+1,
                lease_until=now()+interval '30 minutes',updated_at=now()
                FROM next WHERE j.id=next.id RETURNING j.id,j.checksum,j.input::text,j.attempt
                """, (row, index) -> new Job(row.getObject(1, UUID.class), row.getString(2),
                row.getString(3), row.getInt(4)), collection);
        for (Job job : jobs) {
            try {
                Input input = json.readValue(job.input(), Input.class);
                var chunks = MarkdownChunks.split(input.content(), input.title());
                if (chunks.isEmpty() || chunks.size() > 64) {
                    throw new IllegalArgumentException("Invalid chunk count");
                }
                var vectors = new ArrayList<String>();
                for (var chunk : chunks) {
                    vectors.add(embeddings.vector(chunk.text(), false));
                }
                transaction.executeWithoutResult(status -> publish(job, input, chunks, vectors));
            } catch (RuntimeException | JsonProcessingException failure) {
                db.update("""
                        UPDATE ingestion_jobs SET state='FAILED',error_code='INGESTION_FAILED',updated_at=now()
                        WHERE id=? AND attempt=? AND state='RUNNING'
                        """, job.id(), job.attempt());
            }
        }
    }

    private void publish(Job job, Input input, List<MarkdownChunks.Chunk> chunks, List<String> vectors) {
        int claimed = db.update("""
                UPDATE ingestion_jobs SET updated_at=now()
                WHERE id=? AND attempt=? AND state='RUNNING' AND lease_until>now()
                """, job.id(), job.attempt());
        if (claimed == 0) {
            return;
        }
        db.update("""
                INSERT INTO knowledge_documents (id,source_key,service,environment,collection_id)
                VALUES (?,?,?,?,?) ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), input.sourceKey(), input.service(), input.environment(), collection);
        UUID document = db.queryForObject("""
                SELECT id FROM knowledge_documents WHERE source_key=? AND collection_id=?
                AND service=? AND environment=? FOR UPDATE
                """, UUID.class, input.sourceKey(), collection, input.service(), input.environment());
        UUID version = UUID.randomUUID();
        int added = db.update("""
                INSERT INTO knowledge_versions (id,document_id,checksum,title,kind,content)
                VALUES (?,?,?,?,?,?) ON CONFLICT (document_id,checksum) DO NOTHING
                """, version, document, job.checksum(), input.title(), input.kind(), input.content());
        if (added == 0) {
            version = db.queryForObject("SELECT id FROM knowledge_versions WHERE document_id=? AND checksum=?",
                    UUID.class, document, job.checksum());
        } else {
            for (var chunk : chunks) {
                db.update("""
                        INSERT INTO document_chunks (id,version_id,chunk_index,heading,start_offset,end_offset,chunk_text,embedding)
                        VALUES (?,?,?,?,?,?,?,CAST(? AS public.vector))
                        """, UUID.randomUUID(), version, chunk.index(), chunk.heading(), chunk.start(),
                        chunk.end(), chunk.text(), vectors.get(chunk.index()));
            }
            db.update("UPDATE knowledge_documents SET published_version=? WHERE id=?", version, document);
        }
        db.update("""
                UPDATE ingestion_jobs SET state='COMPLETE',document_id=?,version_id=?,updated_at=now()
                WHERE id=?
                """, document, version, job.id());
    }

    public List<SearchHit> search(String query, boolean semanticOnly,String service,String environment) {
        return search(query, semanticOnly ? Strategy.SEMANTIC : Strategy.HYBRID,service,environment);
    }

    public enum Strategy { SEMANTIC, LEXICAL, STRICT_HYBRID, HYBRID }

    public List<SearchHit> search(String query, Strategy strategy,String service,String environment) {
        check(service,environment);
        List<Map<String, Object>> semantic = strategy == Strategy.LEXICAL ? List.of() :
                db.queryForList(COLUMNS + "c.embedding OPERATOR(public.<=>) CAST(? AS public.vector) AS score "
                        + SCOPE + " ORDER BY score ASC, d.source_key, c.start_offset LIMIT 20",
                        embeddings.vector(query, true), collection,service,environment);
        List<Map<String, Object>> lexical = strategy == Strategy.SEMANTIC ? List.of() : lexical(query,service,environment);
        // A natural-language question often contains terms absent from an otherwise useful chunk.
        // Preserve explicit web-search operators and prefer strict matches whenever possible.
        if (lexical.isEmpty() && (strategy == Strategy.HYBRID || strategy == Strategy.LEXICAL)) {
            String relaxed = relaxedQuery(query);
            if (!relaxed.isBlank()) {
                lexical = lexical(relaxed,service,environment);
            }
        }
        var candidates = new HashMap<UUID, Candidate>();
        rank(semantic, candidates, true);
        rank(lexical, candidates, false);
        var selected = new ArrayList<SearchHit>();
        var perDocument = new HashMap<UUID, Integer>();
        var ranked = candidates.values().stream().sorted(Comparator.comparingDouble(Candidate::rank)
                .reversed().thenComparing(c -> c.fields().get("source_key").toString())
                .thenComparingInt(c -> (int) c.fields().get("start_offset"))).toList();
        // Prefer distinct sources before allocating a second chunk to any document.
        int firstLimit = strategy == Strategy.HYBRID ? 1 : 2;
        for (int limit = firstLimit; limit <= 2; limit++) {
            for (var candidate : ranked) {
                UUID document = (UUID) candidate.fields().get("document_id");
                var hit = candidate.hit();
                boolean overlaps = selected.stream().anyMatch(existing -> existing.documentId().equals(document)
                        && existing.start() < hit.end() && hit.start() < existing.end());
                if (!overlaps && perDocument.getOrDefault(document, 0) < limit) {
                    selected.add(hit);
                    perDocument.merge(document, 1, Integer::sum);
                }
                if (selected.size() == 6) {
                    return List.copyOf(selected);
                }
            }
        }
        return List.copyOf(selected);
    }

    private List<Map<String, Object>> lexical(String query,String service,String environment) {
        return db.queryForList(COLUMNS
                + "ts_rank_cd(c.search_vector,websearch_to_tsquery('simple',?)) AS score " + SCOPE
                + " AND c.search_vector @@ websearch_to_tsquery('simple',?)"
                + " ORDER BY score DESC,d.source_key,c.start_offset LIMIT 20", query, collection,service,environment,query);
    }

    static String relaxedQuery(String query) {
        if (query.indexOf('"') >= 0 || query.matches("(?is).*(?:^|\\s)(?:-|or\\b).*")) {
            return "";
        }
        return java.util.Arrays.stream(query.toLowerCase(java.util.Locale.ROOT).split("[^a-z0-9_]+"))
                .filter(term -> term.length() >= 3 && !java.util.Set.of("the", "and", "with", "from", "for",
                        "what", "when", "how", "are", "why", "this", "that", "was", "has").contains(term))
                .distinct().limit(16).collect(java.util.stream.Collectors.joining(" OR "));
    }

    private static void rank(List<Map<String, Object>> rows, Map<UUID, Candidate> candidates, boolean semantic) {
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            UUID id = (UUID) row.get("id");
            Candidate previous = candidates.getOrDefault(id, new Candidate(row, null, null, null, null));
            double score = ((Number) row.get("score")).doubleValue();
            candidates.put(id, semantic ? new Candidate(row, i + 1, previous.lexical(), score, previous.lexicalScore())
                    : new Candidate(previous.fields(), previous.semantic(), i + 1, previous.distance(), score));
        }
    }

    private Map<String, Object> one(String sql, Object... parameters) {
        var rows = db.queryForList(sql, parameters);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Knowledge record not found");
        }
        return rows.getFirst();
    }

    private String encode(Input input) {
        try {
            return json.writeValueAsString(input);
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Invalid knowledge input");
        }
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }

    private record Job(UUID id, String checksum, String input, int attempt) {}

    private record Candidate(Map<String, Object> fields, Integer semantic, Integer lexical,
                             Double distance, Double lexicalScore) {
        double rank() {
            return (semantic == null ? 0 : 1.0 / (60 + semantic))
                    + (lexical == null ? 0 : 1.0 / (60 + lexical));
        }

        SearchHit hit() {
            return new SearchHit((UUID) fields.get("id"), (UUID) fields.get("document_id"),
                    (UUID) fields.get("version_id"), (String) fields.get("source_key"), (String) fields.get("title"),
                    (String) fields.get("heading"), (Integer) fields.get("start_offset"),
                    (Integer) fields.get("end_offset"), (String) fields.get("chunk_text"),
                    semantic, lexical, distance, lexicalScore, rank());
        }
    }

    public record SearchHit(UUID chunkId, UUID documentId, UUID versionId, String sourceKey, String title, String heading,
            int start, int end, String excerpt, Integer semanticRank, Integer lexicalRank,
            Double cosineDistance, Double lexicalScore, double fusionScore) {}
}
