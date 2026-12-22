package com.diegus.chatbotlallastra.infrastructure.observability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class PrivacySafeLoggingTest {
    @Test
    void logsOnlyStableAdapterAndReasonFields(CapturedOutput output) {
        PrivacySafeLogger logger = new PrivacySafeLogger();

        logger.degraded(PrivacySafeLogger.Adapter.LANGUAGE_MODEL, PrivacySafeLogger.Reason.TIMEOUT);

        assertThat(output.getOut())
                .contains("\"adapter\":\"language-model\"", "\"reason\":\"timeout\"")
                .doesNotContain("session-123", "guest@example.test", "access-token", "message body");
    }
}
