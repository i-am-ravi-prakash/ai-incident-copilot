package com.ravi.incidentcopilot.copilot.incident;

import org.junit.jupiter.api.Test;
import com.ravi.incidentcopilot.copilot.agent.AgentModels;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = IncidentEndpoints.class, properties = {
        "API_VIEWER_TOKEN=test-viewer-aaaaaaaaaaaaaaaaaaaaaaa",
        "API_OPERATOR_TOKEN=test-operator-bbbbbbbbbbbbbbbbbbbbb",
        "UI_VIEWER_PASSWORD=test-ui-viewer",
        "UI_OPERATOR_PASSWORD=test-ui-operator"
})
@Import({IntakeSecurity.class, AgentModels.class})
class IntakeSecurityTest {
    @org.springframework.test.context.bean.override.convention.TestBean(methodName =
            "com.ravi.incidentcopilot.copilot.incident.TestScopes#registry")
    com.ravi.incidentcopilot.contracts.ServiceRegistry registry;

    @Autowired MockMvc mvc;
    @MockitoBean IncidentIntake intake;

    @Test
    void apiRequiresBearerAndReturnsProblemDetails() throws Exception {
        mvc.perform(get("/api/v1/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void viewerCanReadButCannotQueueWork() throws Exception {
        String authorization = "Bearer test-viewer-aaaaaaaaaaaaaaaaaaaaaaa";
        mvc.perform(get("/api/v1/status").header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modelCalls").value(false));
        mvc.perform(post("/api/v1/incidents").header("Authorization", authorization))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verifyNoInteractions(intake);
    }
}
