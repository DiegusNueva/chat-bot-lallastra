package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.GuestIntent;

import java.util.Locale;

public interface IntentClassificationPort {
    GuestIntent classify(String message, Locale language);
}
