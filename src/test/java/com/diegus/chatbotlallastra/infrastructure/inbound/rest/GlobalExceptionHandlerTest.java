package com.diegus.chatbotlallastra.infrastructure.inbound.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class GlobalExceptionHandlerTest {

    @Test
    void adviceIsRegisteredInRestInboundPackage() {
        assertThat(GlobalExceptionHandler.class.getPackageName())
                .isEqualTo("com.diegus.chatbotlallastra.infrastructure.inbound.rest");
        assertThat(GlobalExceptionHandler.class)
                .hasAnnotation(org.springframework.web.bind.annotation.RestControllerAdvice.class);
    }

    @Test
    void validationErrorsReturnSafeProblemDetails() throws Exception {
        MockMvc mockMvc = standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    assertThat(body).doesNotContain("stackTrace", "java.lang.", "secret");
                });
    }

    @Test
    void unexpectedErrorsDoNotExposeInternalMessages() throws Exception {
        MockMvc mockMvc = standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"valid\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    assertThat(body).doesNotContain(
                            "internal-secret-value",
                            "ProbeController",
                            "IllegalStateException",
                            "stackTrace");
                });
    }

    @RestController
    static class ProbeController {

        @PostMapping("/probe")
        void probe(@Valid @RequestBody ProbeRequest request) {
            throw new IllegalStateException("internal-secret-value");
        }
    }

    record ProbeRequest(@NotBlank String value) {
    }
}
