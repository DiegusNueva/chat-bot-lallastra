package com.diegus.chatbotlallastra.domain.port.out;

import com.diegus.chatbotlallastra.domain.model.ContactOption;

import java.util.List;

public interface ContactOptionsPort {
    List<ContactOption> getConfiguredOptionsInPriorityOrder();
}
