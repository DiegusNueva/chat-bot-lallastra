package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContactFallbackServiceTest {
    private final ContactOptionsPort contactOptionsPort = mock(ContactOptionsPort.class);
    private final ContactFallbackService service = new ContactFallbackService(contactOptionsPort);

    @Test
    void rendersConfiguredOptionsInPriorityOrder() {
        when(contactOptionsPort.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of(
                new ContactOption(ContactChannel.PHONE, "+34 000 000 000"),
                new ContactOption(ContactChannel.WHATSAPP, "+34 111 111 111"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test")));

        String message = service.createFallbackMessage(Locale.ENGLISH);

        assertThat(message).containsSubsequence(
                "phone: +34 000 000 000",
                "WhatsApp: +34 111 111 111",
                "email: guest@example.test");
    }

    @Test
    void rendersOnlyConfiguredOptions() {
        when(contactOptionsPort.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of(
                new ContactOption(ContactChannel.WHATSAPP, "+34 111 111 111"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test")));

        String message = service.createFallbackMessage(Locale.ENGLISH);

        assertThat(message).containsSubsequence(
                "WhatsApp: +34 111 111 111",
                "email: guest@example.test");
        assertThat(message).doesNotContain("phone:");
    }

    @Test
    void returnsLocalizedGenericInstructionWhenNoOptionsAreConfigured() {
        when(contactOptionsPort.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of());

        assertThat(service.createFallbackMessage(Locale.forLanguageTag("es")))
                .contains("Ponte en contacto directamente con el alojamiento")
                .doesNotContain("teléfono:", "WhatsApp:", "correo electrónico:");
        assertThat(service.createFallbackMessage(Locale.ENGLISH))
                .contains("Please contact the accommodation directly");
    }
}
