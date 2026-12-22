package com.diegus.chatbotlallastra.contract;

import com.diegus.chatbotlallastra.infrastructure.inbound.rest.ChatDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ChatApiContractTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void openApiContractRequiresPrivacyNoticeAndGuestSafeResponseFields() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> components = map(contract.get("components"));
        Map<String, Object> schemas = map(components.get("schemas"));
        Map<String, Object> responseSchema = map(schemas.get("ChatResponse"));
        Map<String, Object> noticeSchema = map(schemas.get("PrivacyNotice"));
        assertThat(list(responseSchema.get("required")))
                .contains("answer", "sources", "grounded", "fallback", "confirmationRequired", "privacyNotice");
        assertThat(list(noticeSchema.get("required"))).containsExactly("text", "version", "url");

        var response = objectMapper.valueToTree(new ChatDtos.ChatResponse(
                "Answer.", java.util.List.of(), true, false, false,
                new ChatDtos.PrivacyNotice("Notice", "v1", "https://privacy.example.test")));
        assertThat(response.fieldNames()).toIterable().containsExactlyInAnyOrder(
                "answer", "sources", "grounded", "fallback", "confirmationRequired", "privacyNotice");
        assertThat(response.path("privacyNotice").fieldNames()).toIterable()
                .containsExactlyInAnyOrder("text", "version", "url");
    }

    @Test
    void openApiContractDeclaresRequestValidationAndSourceKinds() throws Exception {
        Map<String, Object> contract = loadContract();
        Map<String, Object> schemas = map(map(contract.get("components")).get("schemas"));
        Map<String, Object> request = map(schemas.get("ChatRequest"));
        Map<String, Object> requestProperties = map(request.get("properties"));
        Map<String, Object> sessionId = map(requestProperties.get("sessionId"));
        Map<String, Object> message = map(requestProperties.get("message"));
        Map<String, Object> checkIn = map(requestProperties.get("checkIn"));
        Map<String, Object> checkOut = map(requestProperties.get("checkOut"));
        Map<String, Object> adults = map(requestProperties.get("adults"));
        Map<String, Object> sourceProperties = map(map(schemas.get("SourceAttribution")).get("properties"));
        Map<String, Object> sourceType = map(sourceProperties.get("type"));

        assertThat(sessionId.get("format")).isEqualTo("uuid");
        assertThat(message.get("minLength")).isEqualTo(1);
        assertThat(message.get("maxLength")).isEqualTo(4000);
        assertThat(checkIn.get("format")).isEqualTo("date");
        assertThat(checkOut.get("format")).isEqualTo("date");
        assertThat(adults.get("minimum")).isEqualTo(1);
        assertThat(list(sourceType.get("enum"))).contains("web", "fallback");
        assertThat(list(map(schemas.get("Accommodation")).get("enum")))
                .containsExactly("hotel-rural", "apartamentos");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadContract() throws Exception {
        try (var input = Files.newInputStream(Path.of(
                "specs/001-llastra-guest-assistant/contracts/chat-api.yaml"))) {
            return new Yaml().load(input);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private List<Object> list(Object value) {
        return (List<Object>) value;
    }
}
