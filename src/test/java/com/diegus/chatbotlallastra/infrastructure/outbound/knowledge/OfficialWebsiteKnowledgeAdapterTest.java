package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIndexPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class OfficialWebsiteKnowledgeAdapterTest {
    @Test
    void configuredReaderUsesConnectAndReadLimitsWithoutOpeningNetworkConnections() {
        KnowledgeIndexPort indexPort = mock(KnowledgeIndexPort.class);
        OfficialWebsiteKnowledgeAdapter adapter = new OfficialWebsiteKnowledgeAdapter(
                new AssistantProperties.Knowledge(null, null, null, null),
                indexPort, Duration.ofSeconds(2), Duration.ofSeconds(3));

        assertThat(adapter.configuredConnectTimeout()).isEqualTo(Duration.ofSeconds(2));
        assertThat(adapter.configuredReadTimeout()).isEqualTo(Duration.ofSeconds(3));
        adapter.ingestConfiguredContent();

        verifyNoInteractions(indexPort);
    }

    @Test
    void onlyConfiguredHostPagesAreAllowedAndNonContentMarkupIsDiscarded() {
        OfficialWebsiteKnowledgeAdapter adapter = new OfficialWebsiteKnowledgeAdapter(
                new AssistantProperties.Knowledge(null, null, null, null),
                mock(KnowledgeIndexPort.class), Duration.ofSeconds(2), Duration.ofSeconds(3));
        URI root = URI.create("https://hotel.example.test/");

        assertThat(adapter.allowlistedUri("https://hotel.example.test/rooms", root))
                .isEqualTo(URI.create("https://hotel.example.test/rooms"));
        assertThat(adapter.allowlistedUri("https://attacker.example.test/rooms", root)).isNull();
        assertThat(adapter.allowlistedUri("https://hotel.example.test/rooms?token=secret", root)).isNull();
        assertThat(adapter.readableText("""
                <html><body><p>Breakfast is served.</p><script>hidden secret</script>
                <style>hidden styles</style><form>private form</form></body></html>
                """)).contains("Breakfast is served.")
                .doesNotContain("hidden secret", "hidden styles", "private form");
        assertThat(adapter.split("a ".repeat(1400))).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(1200));
    }
}
