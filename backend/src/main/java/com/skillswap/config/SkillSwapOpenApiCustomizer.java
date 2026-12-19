package com.skillswap.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

/** Documents the application's actual success statuses and problem responses. */
@Component
public class SkillSwapOpenApiCustomizer implements OpenApiCustomizer {
    private static final Set<String> CREATED = Set.of(
        "POST /api/auth/register", "POST /api/users/me/availability", "POST /api/users/me/skills",
        "POST /api/exchanges", "POST /api/sessions", "POST /api/reviews");
    private static final Set<String> NO_CONTENT = Set.of(
        "GET /api/auth/csrf", "POST /api/auth/logout", "PUT /api/users/me/password",
        "DELETE /api/users/me/availability/{interval}", "DELETE /api/users/me/skills/{id}",
        "PATCH /api/notifications/read-all", "DELETE /api/notifications/{id}",
        "DELETE /api/reviews/{id}", "POST /api/users/{id}/block", "DELETE /api/users/{id}/block");
    private static final Set<String> AUTH_LIMITED = Set.of(
        "/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/users/me/password");

    @Override
    public void customise(OpenAPI api) {
        if (api.getComponents() == null) api.setComponents(new Components());
        var problem = new ObjectSchema()
            .addProperty("type", new StringSchema().format("uri"))
            .addProperty("title", new StringSchema())
            .addProperty("status", new IntegerSchema())
            .addProperty("detail", new StringSchema())
            .addProperty("instance", new StringSchema().format("uri"))
            .addProperty("errors", new MapSchema().additionalProperties(new StringSchema()))
            .addProperty("retryAfterSeconds", new IntegerSchema());
        problem.setAdditionalProperties(true);
        api.getComponents().addSchemas("ProblemDetails", problem);
        if (api.getPaths() == null) return;
        api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
            String key = method.name() + " " + path;
            ApiResponses responses = operation.getResponses();
            if (responses == null) {
                responses = new ApiResponses();
                operation.setResponses(responses);
            }
            String status = CREATED.contains(key) ? "201" : NO_CONTENT.contains(key) ? "204"
                : key.equals("POST /api/reports") ? "202" : null;
            if (status != null) {
                ApiResponse success = responses.remove("200");
                if (success == null) success = new ApiResponse();
                success.setDescription(status.equals("201") ? "Created" : status.equals("202") ? "Accepted" : "No content");
                if (!status.equals("201")) success.setContent(null);
                responses.addApiResponse(status, success);
            }
            boolean secured = operation.getSecurity() != null && !operation.getSecurity().isEmpty();
            boolean mutation = !method.name().equals("GET") && !method.name().equals("HEAD");
            if (mutation) {
                operation.addParametersItem(new HeaderParameter().name("X-XSRF-TOKEN").required(true)
                    .description("Value of the XSRF-TOKEN cookie obtained from GET /api/auth/csrf.")
                    .schema(new StringSchema()));
            }
            addProblem(responses, "400", "Invalid request");
            if (secured || path.equals("/api/auth/login") || path.equals("/api/auth/refresh"))
                addProblem(responses, "401", "Authentication required or failed");
            if (secured || mutation) addProblem(responses, "403", "Authorization or CSRF validation failed");
            if (path.contains("{")) addProblem(responses, "404", "Resource not found or inaccessible");
            if (key.equals("POST /api/auth/register") || mutation && !path.startsWith("/api/auth/"))
                addProblem(responses, "409", "Resource state conflict");
            if (rateLimited(path, mutation)) {
                addProblem(responses, "429", "Rate limit exceeded");
                responses.get("429").addHeaderObject("Retry-After", new Header().schema(new IntegerSchema())
                    .description("Seconds until the rate limit window resets."));
            }
            addProblem(responses, "500", "Unexpected server error");
            addProblem(responses, "503", "Data service unavailable");
        }));
    }

    private static void addProblem(ApiResponses responses, String status, String description) {
        if (responses.containsKey(status)) return;
        var content = new Content().addMediaType("application/problem+json",
            new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetails")));
        responses.addApiResponse(status, new ApiResponse().description(description).content(content));
    }

    private static boolean rateLimited(String path, boolean mutation) {
        return AUTH_LIMITED.contains(path)
            || path.equals("/api/matches") || path.startsWith("/api/matches/")
            || path.equals("/api/users/search") || path.equals("/api/admin/dashboard")
            || path.startsWith("/api/admin/analytics/")
            || mutation && (path.startsWith("/api/admin/") || path.startsWith("/api/exchanges")
                || path.startsWith("/api/sessions") || path.startsWith("/api/reviews")
                || path.startsWith("/api/notifications") || path.equals("/api/reports")
                || path.endsWith("/block") || path.equals("/api/users/me/notification-preferences"));
    }
}
