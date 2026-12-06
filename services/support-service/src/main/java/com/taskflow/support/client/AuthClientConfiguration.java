package com.taskflow.support.client;

import feign.Retryer;
import org.springframework.context.annotation.Bean;

public class AuthClientConfiguration {
    @Bean
    Retryer authServiceRetryer() {
        return Retryer.NEVER_RETRY;
    }
}
