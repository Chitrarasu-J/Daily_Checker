package com.dailychecker.config;

import com.dailychecker.security.EncryptedStringConverter;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class AppConfig {

    @Value("${AES_SECRET_KEY:}")
    private String aesSecretKey;

    @PostConstruct
    public void configureEncryption() {
        EncryptedStringConverter.setConfiguredSecret(aesSecretKey);
    }

    @Bean
    public RestClient restClient(RestClient.Builder builder) {
        return builder.build();
    }
}
