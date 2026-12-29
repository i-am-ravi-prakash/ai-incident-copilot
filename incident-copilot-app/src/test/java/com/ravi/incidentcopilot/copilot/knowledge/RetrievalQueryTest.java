package com.ravi.incidentcopilot.copilot.knowledge;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class RetrievalQueryTest {
    @Test
    void relaxesProseWithoutRemovingErrorIdentifiers() {
        assertThat(KnowledgeStore.relaxedQuery("Why are DB_TIMEOUT failures with failures?"))
                .isEqualTo("db_timeout OR failures");
    }

    @Test
    void neverBroadensExplicitSearchOperators() {
        for (String query : java.util.List.of("lookup -cache", "\"slow lookup\"", "lookup OR cache", "-delay")) {
            assertThat(KnowledgeStore.relaxedQuery(query)).isEmpty();
        }
    }
}
