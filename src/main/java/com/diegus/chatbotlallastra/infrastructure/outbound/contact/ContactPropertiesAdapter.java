package com.diegus.chatbotlallastra.infrastructure.outbound.contact;

import com.diegus.chatbotlallastra.domain.model.ContactChannel;
import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.ContactProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public final class ContactPropertiesAdapter implements ContactOptionsPort {
    private final ContactProperties properties;

    public ContactPropertiesAdapter(ContactProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<ContactOption> getConfiguredOptionsInPriorityOrder() {
        List<ContactOption> options = new ArrayList<>(3);
        addIfConfigured(options, ContactChannel.PHONE, properties.phone());
        addIfConfigured(options, ContactChannel.WHATSAPP, properties.whatsappNumber());
        addIfConfigured(options, ContactChannel.EMAIL, properties.email());
        return List.copyOf(options);
    }

    private void addIfConfigured(List<ContactOption> options, ContactChannel channel, String value) {
        if (value != null && !value.isBlank()) {
            options.add(new ContactOption(channel, value.strip()));
        }
    }
}
