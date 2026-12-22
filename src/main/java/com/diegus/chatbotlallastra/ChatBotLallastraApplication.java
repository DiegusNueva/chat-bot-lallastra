package com.diegus.chatbotlallastra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ChatBotLallastraApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatBotLallastraApplication.class, args);
    }

}
