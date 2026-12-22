package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

@Component
public final class ContactOptionsStartupValidator implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(ContactOptionsStartupValidator.class);
    private static final Profiles PRODUCTION_PROFILES = Profiles.of("prod", "production");

    private final ContactOptionsPort contactOptionsPort;
    private final Environment environment;

    public ContactOptionsStartupValidator(ContactOptionsPort contactOptionsPort, Environment environment) {
        this.contactOptionsPort = contactOptionsPort;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!contactOptionsPort.getConfiguredOptionsInPriorityOrder().isEmpty()) {
            return;
        }
        if (environment.acceptsProfiles(PRODUCTION_PROFILES)) {
            throw new IllegalStateException(
                    "Configure at least one of CONTACT_PHONE, WHATSAPP_NUMBER, or CONTACT_EMAIL for production.");
        }
        LOGGER.warn("No contact options configured; generic contact fallback messages will be used.");
    }
}
