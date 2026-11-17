package com.taskflow.project.client;

import feign.Client;
import feign.codec.Decoder;
import feign.codec.ErrorDecoder;
import feign.Request;
import feign.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FeignClientProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

import java.io.IOException;

/**
 * Feign client configuration for the Organization Service client.
 * <p>Configures:
 * <ul>
 *   <li>Default client ({@link Client}) provided by Spring Cloud OpenFeign.</li>
 *   <li>{@link OrganizationServiceErrorDecoder}: throws {@link ServiceUnavailableException} for network/timeout/5xx,
 *       and returns {@code null} for 404 so {@link OrganizationMembershipDecoder} can map it to {@code Optional.empty()}.</li>
 *   <li>{@link OrganizationMembershipDecoder}: maps 2xx body to {@link OrgMembership}.</li>
 *   <li>Per-client connect/read timeouts via {@code spring.cloud.openfeign.client.config.organization-service}.</li>
 * </ul>
 */
@Configuration
public class OrganizationFeignConfiguration {

    private static final Logger log = LoggerFactory.getLogger(OrganizationFeignConfiguration.class);

    /**
     * Adds the {@code X-Internal-Token} header from {@code INTERNAL_API_TOKEN}
     * (bound to {@code taskflow.internal-api-token}).
     */
    @Bean
    public feign.RequestInterceptor organizationServiceRequestInterceptor(
            @org.springframework.beans.factory.annotation.Value("${taskflow.internal-api-token:}") String internalApiToken) {
        return template -> {
            if (internalApiToken != null && !internalApiToken.isBlank()) {
                template.header("X-Internal-Token", internalApiToken);
            }
        };
    }

    /**
     * Decodes a 2xx response body into {@link OrgMembership}.
     * <p>404 is mapped to {@code null} so the gateway returns {@code Optional.empty()}.</p>
     */
    @Bean
    public Decoder organizationMembershipDecoder(org.springframework.beans.factory.annotation.Autowired ObjectMapper objectMapper) {
        return new OrganizationMembershipDecoder(objectMapper);
    }

    /**
     * Error decoder: 404 -> null (handled by decoder); 5xx/network/timeout -> ServiceUnavailableException.
     */
    @Bean
    public ErrorDecoder organizationServiceErrorDecoder() {
        return new OrganizationServiceErrorDecoder();
    }
}
