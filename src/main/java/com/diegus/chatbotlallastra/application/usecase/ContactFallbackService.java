package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.ContactOption;
import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

public final class ContactFallbackService {
    private final ContactOptionsPort contactOptionsPort;

    public ContactFallbackService(ContactOptionsPort contactOptionsPort) {
        this.contactOptionsPort = Objects.requireNonNull(contactOptionsPort);
    }

    public String createFallbackMessage(Locale locale) {
        Objects.requireNonNull(locale, "locale must not be null");
        List<ContactOption> options = contactOptionsPort.getConfiguredOptionsInPriorityOrder();
        if (options.isEmpty()) {
            return isSpanish(locale)
                    ? "No podemos confirmar la información ahora. Ponte en contacto directamente con el alojamiento."
                    : "We cannot confirm this information right now. Please contact the accommodation directly.";
        }

        String contacts = options.stream()
                .map(option -> format(option, isSpanish(locale)))
                .collect(Collectors.joining("; "));
        return isSpanish(locale)
                ? "Puedes contactar con el alojamiento por: " + contacts + "."
                : "You can contact the accommodation via: " + contacts + ".";
    }

    public boolean hasConfiguredOptions() {
        return !contactOptionsPort.getConfiguredOptionsInPriorityOrder().isEmpty();
    }

    private String format(ContactOption option, boolean spanish) {
        String label = switch (option.channel()) {
            case PHONE -> spanish ? "teléfono" : "phone";
            case WHATSAPP -> "WhatsApp";
            case EMAIL -> spanish ? "correo electrónico" : "email";
        };
        return label + ": " + option.value();
    }

    private boolean isSpanish(Locale locale) {
        return "es".equalsIgnoreCase(locale.getLanguage());
    }
}
