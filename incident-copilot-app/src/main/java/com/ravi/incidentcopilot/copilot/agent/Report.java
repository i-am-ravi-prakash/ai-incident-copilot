package com.ravi.incidentcopilot.copilot.agent;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Report(int schemaVersion, String summary, List<Observation> observations, List<Hypothesis> hypotheses,
                     List<UUID> knowledgeReferences, List<Action> recommendedActions, List<String> unknowns,
                     Disposition disposition) {
    public enum Disposition { ANALYSIS_COMPLETE, INSUFFICIENT_EVIDENCE }
    public enum Support { SUPPORTED, WEAK, CONTRADICTED }
    public record Observation(String text, List<UUID> evidenceIds) {}
    public record Hypothesis(String label, Support supportLevel, List<UUID> supportingEvidenceIds,
                             List<UUID> contradictingEvidenceIds, List<String> missingEvidence) {}
    public record Action(String reason, List<UUID> evidenceIds) {}

    void validate(Map<UUID, String> sources) {
        require(schemaVersion == 1 && disposition != null && text(summary));
        require(list(observations, 12) && list(hypotheses, 6) && list(recommendedActions, 1)
                && strings(unknowns, 8) && list(knowledgeReferences, 12));
        for (var observation : observations) {
            require(text(observation.text()) && references(observation.evidenceIds(), sources, true));
        }
        for (var hypothesis : hypotheses) {
            require(text(hypothesis.label()) && hypothesis.supportLevel() != null
                    && references(hypothesis.supportingEvidenceIds(), sources,
                        hypothesis.supportLevel() == Support.SUPPORTED)
                    && references(hypothesis.contradictingEvidenceIds(), sources, false)
                    && java.util.Collections.disjoint(hypothesis.supportingEvidenceIds(), hypothesis.contradictingEvidenceIds())
                    && strings(hypothesis.missingEvidence(), 8));
        }
        require(references(knowledgeReferences, sources, false)
                && knowledgeReferences.stream().allMatch(id -> "search_knowledge".equals(sources.get(id))));
        require(disposition == Disposition.ANALYSIS_COMPLETE || (recommendedActions.isEmpty() && !unknowns.isEmpty()));
        require(disposition == Disposition.INSUFFICIENT_EVIDENCE || !observations.isEmpty());
        for (var action : recommendedActions) {
            require(text(action.reason()) && references(action.evidenceIds(), sources, true));
        }
    }

    void validateEvidence(Map<UUID, String> sources, Map<UUID, com.fasterxml.jackson.databind.JsonNode> data) {
        validate(sources);
        if (disposition == Disposition.ANALYSIS_COMPLETE) {
            require(observations.stream().flatMap(o -> o.evidenceIds().stream())
                .anyMatch(id -> "ops_search_logs".equals(sources.get(id)) && data.get(id)!=null
                    && data.get(id).path("values").isArray() && !data.get(id).path("values").isEmpty()));
        }
        for (var id : knowledgeReferences) require(data.get(id)!=null && !data.get(id).isEmpty());
    }

    private static boolean strings(List<String> values, int max) {
        return list(values, max) && values.stream().allMatch(Report::text);
    }

    private static boolean list(List<?> values, int max) {
        return values != null && values.size() <= max && values.stream().noneMatch(value -> value == null);
    }

    private static boolean text(String value) {
        return value != null && !value.isBlank() && value.length() <= 1000;
    }

    private static boolean references(List<UUID> ids, Map<UUID, String> sources, boolean required) {
        return list(ids, 12) && (!required || !ids.isEmpty()) && ids.stream().distinct().count() == ids.size()
                && ids.stream().allMatch(sources::containsKey);
    }

    private static void require(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid report or citation");
        }
    }

    /** Apply only after validating the original citations, including any discarded claims. */
    Report requireCitedHypothesis() {
        if (disposition != Disposition.ANALYSIS_COMPLETE || hypotheses.stream().anyMatch(h ->
                h.supportLevel() != Support.CONTRADICTED && !h.supportingEvidenceIds().isEmpty())) {
            return this;
        }
        return new Report(1, "The investigation recorded observations but no evidence-backed explanation.",
                observations, List.of(), knowledgeReferences, List.of(),
                List.of("Review the observations and establish a cause before taking action."),
                Disposition.INSUFFICIENT_EVIDENCE);
    }

    static Report insufficient(String reason) {
        return new Report(1, "The collected evidence does not establish a supported diagnosis.", List.of(), List.of(),
                List.of(), List.of(), List.of(reason), Disposition.INSUFFICIENT_EVIDENCE);
    }
}
