package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class LocalizedGuestReplyServiceTest {
    private final LocalizedGuestReplyService service = new LocalizedGuestReplyService();

    @Test
    void assemblesLocalizedGroundedRepliesAndDeduplicatesAttribution() {
        SourceAttribution web = source(SourceType.WEB);
        SourceAttribution misterPlan = source(SourceType.MISTER_PLAN);

        GuestReply reply = service.assemble(List.of(
                new GuestReply("El desayuno se sirve de 8 a 10.", List.of(web), true, false),
                new GuestReply("Hay disponibilidad, sujeta a confirmación.", List.of(misterPlan), true, false)),
                Locale.forLanguageTag("es"));

        assertThat(reply.answer()).contains("El desayuno", "Hay disponibilidad", "confirmación");
        assertThat(reply.sources()).containsExactly(web, misterPlan);
        assertThat(reply.grounded()).isTrue();
        assertThat(reply.fallback()).isFalse();
    }

    @Test
    void fallbackReplyMarksWholeAssemblyDegradedWithoutDroppingWebAttribution() {
        SourceAttribution web = source(SourceType.WEB);
        SourceAttribution fallback = source(SourceType.FALLBACK);
        GuestReply reply = service.assemble(List.of(
                new GuestReply("Breakfast is served.", List.of(web), true, false),
                new GuestReply("Contact the accommodation.", List.of(fallback), false, true)),
                Locale.ENGLISH);

        assertThat(reply.answer()).contains("Breakfast is served", "Contact the accommodation");
        assertThat(reply.sources()).containsExactly(web, fallback);
        assertThat(reply.grounded()).isFalse();
        assertThat(reply.fallback()).isTrue();
    }

    private SourceAttribution source(SourceType type) {
        return new SourceAttribution(type, type.name(), null);
    }
}
