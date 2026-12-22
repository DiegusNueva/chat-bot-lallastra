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
        ContactProperties properties = new ContactProperties("  +34 000 000 000 ", " ", "guest@example.test");
        ContactPropertiesAdapter adapter = new ContactPropertiesAdapter(properties);

        assertThat(adapter.getConfiguredOptionsInPriorityOrder()).containsExactly(
                new ContactOption(ContactChannel.PHONE, "+34 000 000 000"),
                new ContactOption(ContactChannel.EMAIL, "guest@example.test"));
    }

    @Test
    void returnsNoOptionsWhenAllPropertiesAreMissing() {
        ContactPropertiesAdapter adapter = new ContactPropertiesAdapter(new ContactProperties(null, null, null));

        assertThat(adapter.getConfiguredOptionsInPriorityOrder()).isEqualTo(List.of());
    }
}
