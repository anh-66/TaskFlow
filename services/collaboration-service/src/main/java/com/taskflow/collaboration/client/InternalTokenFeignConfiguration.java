package com.taskflow.collaboration.client;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalTokenFeignConfiguration {

    @Bean
    RequestInterceptor internalApiTokenRequestInterceptor(
            @Value("${taskflow.internal-api-token:}") String internalApiToken) {
        return template -> {
            if (internalApiToken != null && !internalApiToken.isBlank()) {
                template.header("X-Internal-Token", internalApiToken);
            }
        };
    }
}
