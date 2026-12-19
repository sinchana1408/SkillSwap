package com.skillswap.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkillSwapOpenApiCustomizerTest {
    @Test void documentsCreatedResponsesSecurityAndCsrf() {
        var operation = new Operation().addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
        var api = new OpenAPI().paths(new Paths().addPathItem("/api/exchanges", new PathItem().post(operation)));
        new SkillSwapOpenApiCustomizer().customise(api);

        assertTrue(operation.getResponses().containsKey("201"));
        assertFalse(operation.getResponses().containsKey("200"));
        assertTrue(operation.getResponses().containsKey("401"));
        assertTrue(operation.getResponses().containsKey("403"));
        assertTrue(operation.getResponses().containsKey("429"));
        assertNotNull(operation.getResponses().get("400").getContent().get("application/problem+json"));
        assertEquals("X-XSRF-TOKEN", operation.getParameters().get(0).getName());
        assertTrue(api.getComponents().getSchemas().containsKey("ProblemDetails"));
    }

    @Test void documentsEmptyResponsesAndPublicAuthentication() {
        var csrf = new Operation();
        var report = new Operation().addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
        var login = new Operation();
        var api = new OpenAPI().paths(new Paths()
            .addPathItem("/api/auth/csrf", new PathItem().get(csrf))
            .addPathItem("/api/auth/login", new PathItem().post(login))
            .addPathItem("/api/reports", new PathItem().post(report)));
        new SkillSwapOpenApiCustomizer().customise(api);
        assertTrue(csrf.getResponses().containsKey("204"));
        assertTrue(report.getResponses().containsKey("202"));
        assertTrue(login.getResponses().containsKey("401"));
        assertTrue(login.getResponses().containsKey("429"));
        assertFalse(csrf.getResponses().containsKey("401"));
    }
}
