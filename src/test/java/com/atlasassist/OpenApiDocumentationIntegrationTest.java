package com.atlasassist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class OpenApiDocumentationIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void should_document_security_examples_and_error_responses_for_all_endpoints() throws Exception {
        String response = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode document = objectMapper.readTree(response);

        assertThat(document.path("paths").findValues("operationId")).hasSize(6);
        assertThat(document.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(document.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(document.at("/components/schemas/CreatePaymentInvestigationRequest"
                + "/properties/accountNumber/example").asText()).isEqualTo("ACC-1001");
        assertThat(document.at("/components/schemas/CreateSupportCaseRequest"
                + "/properties/subject/example").asText()).isEqualTo("Payment needs review");

        JsonNode accountResponses = document.at("/paths/~1api~1accounts~1{accountNumber}/get/responses");
        assertThat(accountResponses.has("200")).isTrue();
        assertThat(accountResponses.has("400")).isTrue();
        assertThat(accountResponses.has("401")).isTrue();
        assertThat(accountResponses.has("404")).isTrue();

        JsonNode investigationOperation = document.at("/paths/~1api~1payment-investigations/post");
        assertThat(investigationOperation.path("operationId").asText()).isNotBlank();
        assertThat(investigationOperation.path("responses").has("201")).isTrue();
        assertThat(investigationOperation.path("responses").has("503")).isTrue();

        JsonNode createCaseOperation = document.at("/paths/~1api~1support-cases/post");
        assertThat(createCaseOperation.path("responses").has("200")).isTrue();
        assertThat(createCaseOperation.path("responses").has("201")).isTrue();
        assertThat(createCaseOperation.path("responses").has("409")).isTrue();
        assertThat(parameter(createCaseOperation, "Idempotency-Key").path("required").asBoolean()).isTrue();

        assertThat(document.at("/paths/~1api~1support-cases~1{caseId}/get/operationId").asText()).isNotBlank();
        assertThat(document.at("/paths/~1api~1support-cases/get/operationId").asText()).isNotBlank();
    }

    private static JsonNode parameter(JsonNode operation, String name) {
        for (JsonNode parameter : operation.path("parameters")) {
            if (parameter.path("name").asText().equals(name)) {
                return parameter;
            }
        }
        throw new AssertionError("Missing OpenAPI parameter: " + name);
    }
}
