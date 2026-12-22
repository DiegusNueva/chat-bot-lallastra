package com.diegus.chatbotlallastra.infrastructure.outbound.contact;

import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.infrastructure.configuration.ContactProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContactPropertiesAdapterTest {
    @Test
    void mapsConfiguredPropertiesInPriorityOrderAndOmitsUnsetChannels() {
        ContactProperties properties = new ContactProperties(
                "  +34 000 000 000 ", "+34 111 111 111", "guest@example.test");
        ContactPropertiesAdapter adapter = new ContactPropertiesAdapter(properties);

        assertThat(adapter.getConfiguredOptionsInPriorityOrder()).containsExactly(
                new ContactOption(ContactChannel.PHONE, "+34 000 000 000"),
                new ContactOption(ContactChannel.WHATSAPP, "+34 111 111 111"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test"));
    }

    @Test
    void mapsWhatsAppAsPlainTextAndOmitsUnsetPhoneAndEmail() {
        ContactPropertiesAdapter adapter =
                new ContactPropertiesAdapter(new ContactProperties(null, "+34 111 111 111", " "));

        assertThat(adapter.getConfiguredOptionsInPriorityOrder())
                .containsExactly(new ContactOption(ContactChannel.WHATSAPP, "+34 111 111 111"));
    }

    @Test
    void returnsNoOptionsWhenAllPropertiesAreMissing() {
        ContactPropertiesAdapter adapter = new ContactPropertiesAdapter(new ContactProperties(null, null, null));

        assertThat(adapter.getConfiguredOptionsInPriorityOrder()).isEqualTo(List.of());
    }
}
