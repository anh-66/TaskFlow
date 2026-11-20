package com.taskflow.task.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.RequestInterceptor;
import feign.codec.Decoder;
import feign.codec.ErrorDecoder;
import feign.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;

/**
 * Cau hinh OpenFeign cho Project Service client.
 * Tuong tu OrganizationFeignConfiguration cua project-service.
 *
 * <p>Cau hinh:
 * <ul>
 *   <li>RequestInterceptor them header {@code X-Internal-Token} tu {@code taskflow.internal-api-token}.</li>
 *   <li>ErrorDecoder: 404 tra ve null (bo qua); mang loi/5xx nhem {@link com.taskflow.common.exception.ServiceUnavailableException} (HTTP 503).</li>
 *   <li>Decoder: 404 tra ve null; 2xx map JSON sang DTO.</li>
 *   <li>Timeout connect 2s / read 3s qua {@code spring.cloud.openfeign.client.config.project-service}.</li>
 *   <li>Khong retry vo han (mac dinh cua OpenFeign la khong retry).</li>
 * </ul>
 */
@Configuration
public class ProjectFeignConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ProjectFeignConfiguration.class);

    @Bean
    public feign.RequestInterceptor projectServiceRequestInterceptor(
            @Value("${taskflow.internal-api-token:}") String internalApiToken) {
        return template -> {
            if (internalApiToken != null && !internalApiToken.isBlank()) {
                template.header("X-Internal-Token", internalApiToken);
            }
        };
    }

    @Bean
    public Decoder projectServiceDecoder(ObjectMapper objectMapper) {
        return new feign.optionals.OptionalDecoder(new ProjectServiceDecoder(objectMapper));
    }

    @Bean
    public ErrorDecoder projectServiceErrorDecoder() {
        return new ProjectServiceErrorDecoder();
    }

    /**
     * Map phan hoi 2xx thanh DTO; 404 tra ve null.
     */
    private static class ProjectServiceDecoder implements Decoder {

        private final ObjectMapper objectMapper;

        ProjectServiceDecoder(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        public Object decode(Response response, Type type) throws IOException {
            int status = response.status();
            if (status == 404) {
                return null;
            }
            if (status >= 200 && status < 300) {
                try (InputStream in = response.body().asInputStream()) {
                    return objectMapper.readValue(in, objectMapper.getTypeFactory().constructType(type));
                }
            }
            return null;
        }
    }

    /**
     * Xoa loi: 404 -> null; mang loi/5xx -> ServiceUnavailableException (HTTP 503).
     */
    private static class ProjectServiceErrorDecoder implements ErrorDecoder {

        @Override
        public Exception decode(String methodKey, Response response) {
            int status = response.status();
            if (status == 404) {
                return null;
            }
            if (status >= 500) {
                return new com.taskflow.common.exception.ServiceUnavailableException(
                        "Project service is unavailable (HTTP 503)");
            }
            return new com.taskflow.common.exception.ServiceUnavailableException(
                    "Project service is unavailable (HTTP " + status + ")");
        }
    }
}