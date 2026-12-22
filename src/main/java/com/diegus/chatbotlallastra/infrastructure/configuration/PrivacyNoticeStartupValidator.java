package com.diegus.chatbotlallastra.infrastructure.configuration;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

@Component
public class PrivacyNoticeStartupValidator {

    private final AssistantProperties.PrivacyNotice privacyNotice;

    public PrivacyNoticeStartupValidator(AssistantProperties properties) {
        this.privacyNotice = Objects.requireNonNull(properties.privacyNotice());
        validate();
    }

    private void validate() {
        if (isBlank(privacyNotice.text()) || isBlank(privacyNotice.version()) || isBlank(privacyNotice.url())) {
            throw new IllegalStateException(
                    "PRIVACY_NOTICE_TEXT, PRIVACY_NOTICE_VERSION, and PRIVACY_NOTICE_URL are required");
        }

        URI uri;
        try {
            uri = URI.create(privacyNotice.url());
        } catch (IllegalArgumentException exception) {
            throw invalidUrl();
        }
        if (!uri.isAbsolute()
                || uri.getHost() == null
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw invalidUrl();
        }

        String normalizedText = privacyNotice.text().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (!normalizedText.contains("30 días desde tu última actividad")
                || !normalizedText.contains("30 days after your last activity")) {
            throw new IllegalStateException(
                    "PRIVACY_NOTICE_TEXT must contain the Spanish and English FR-024 retention notice "
                            + "(Spanish notice present: "
                            + normalizedText.contains("30 días desde tu última actividad")
                            + ", English notice present: "
                            + normalizedText.contains("30 days after your last activity") + ")");
        }
    }

    private IllegalStateException invalidUrl() {
        return new IllegalStateException("PRIVACY_NOTICE_URL must be an absolute HTTP or HTTPS URL");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
