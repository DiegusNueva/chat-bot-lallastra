package com.diegus.chatbotlallastra.application.usecase;

import com.diegus.chatbotlallastra.domain.model.GuestReply;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class LocalizedGuestReplyService {
    public GuestReply assemble(List<GuestReply> replies, Locale language) {
        Objects.requireNonNull(replies, "replies must not be null");
        Objects.requireNonNull(language, "language must not be null");
        if (replies.isEmpty()) {
            throw new IllegalArgumentException("At least one reply is required");
        }
        List<GuestReply> availableReplies = replies.stream().filter(Objects::nonNull).toList();
        if (availableReplies.isEmpty()) {
            throw new IllegalArgumentException("At least one reply is required");
        }

        String answer = availableReplies.stream()
                .map(GuestReply::answer)
                .map(String::strip)
                .filter(text -> !text.isEmpty())
                .collect(java.util.stream.Collectors.joining(" "));
        List<SourceAttribution> sources = List.copyOf(new LinkedHashSet<>(
                availableReplies.stream().flatMap(reply -> reply.sources().stream()).toList()));
        boolean fallback = availableReplies.stream().anyMatch(GuestReply::fallback);
        boolean grounded = !fallback && availableReplies.stream().allMatch(GuestReply::grounded)
                && !sources.isEmpty();
        boolean confirmationRequired = availableReplies.stream().anyMatch(GuestReply::confirmationRequired);
        return new GuestReply(answer, sources, grounded, fallback, confirmationRequired);
    }
}
