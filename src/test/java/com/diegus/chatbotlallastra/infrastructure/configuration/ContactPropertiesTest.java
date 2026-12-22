package com.diegus.chatbotlallastra.infrastructure.configuration;

import com.diegus.chatbotlallastra.domain.port.out.ContactOptionsPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class ContactPropertiesTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ContactPropertiesConfiguration.class)
            .withPropertyValues(
                    "contact.phone=${CONTACT_PHONE:}",
                    "contact.whatsapp-number=${WHATSAPP_NUMBER:}",
                    "contact.email=${CONTACT_EMAIL:}");

    @Test
    void bindsValuesFromEnvironmentBackedProperties() {
        contextRunner
                .withPropertyValues(
                        "CONTACT_PHONE=+34 000 000 000",
                        "WHATSAPP_NUMBER=+34 111 111 111",
                        "CONTACT_EMAIL=guest@example.test")
                .run(context -> {
                    ContactProperties properties = context.getBean(ContactProperties.class);
                    assertThat(properties.phone()).isEqualTo("+34 000 000 000");
                    assertThat(properties.whatsappNumber()).isEqualTo("+34 111 111 111");
                    assertThat(properties.email()).isEqualTo("guest@example.test");
                });
    }

    @Test
    void defaultsToEmptyValuesAndSupportsPartialConfiguration() {
        contextRunner.run(context -> {
            ContactProperties properties = context.getBean(ContactProperties.class);
            assertThat(properties.phone()).isEmpty();
            assertThat(properties.whatsappNumber()).isEmpty();
            assertThat(properties.email()).isEmpty();
        });

        contextRunner
                .withPropertyValues("CONTACT_PHONE=+34 000 000 000")
                .run(context -> {
                    ContactProperties properties = context.getBean(ContactProperties.class);
                    assertThat(properties.phone()).isEqualTo("+34 000 000 000");
                    assertThat(properties.whatsappNumber()).isEmpty();
                    assertThat(properties.email()).isEmpty();
                });
    }

    @Test
    void productionRequiresAtLeastOneConfiguredContact() {
        ContactOptionsPort port = mock(ContactOptionsPort.class);
        when(port.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of());
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        ContactOptionsStartupValidator validator =
                new ContactOptionsStartupValidator(port, environment);
        ApplicationArguments arguments = new DefaultApplicationArguments();

        assertThatThrownBy(() -> validator.run(arguments))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Configure at least one of CONTACT_PHONE");
    }

    @Test
    void localProfileWarnsAndContinuesWithoutContactOptions(CapturedOutput output) {
        ContactOptionsPort port = mock(ContactOptionsPort.class);
        when(port.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of());
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("local");
        ContactOptionsStartupValidator validator =
                new ContactOptionsStartupValidator(port, environment);

        validator.run(new DefaultApplicationArguments());

        assertThat(output).contains("No contact options configured");
    }

    @Test
    void testProfileWarnsAndContinuesWithoutContactOptions(CapturedOutput output) {
        ContactOptionsPort port = mock(ContactOptionsPort.class);
        when(port.getConfiguredOptionsInPriorityOrder()).thenReturn(List.of());
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("test");

        new ContactOptionsStartupValidator(port, environment).run(new DefaultApplicationArguments());

        assertThat(output).contains("No contact options configured");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ContactProperties.class)
    static class ContactPropertiesConfiguration {
    }
}
