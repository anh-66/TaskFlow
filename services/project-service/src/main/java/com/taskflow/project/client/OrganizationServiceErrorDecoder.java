package com.taskflow.project.client;


import feign.Response;
import feign.codec.ErrorDecoder;
import com.taskflow.common.exception.ServiceUnavailableException;

import java.io.IOException;

/**
 * Error decoder for the Organization Service client.
 * <p>
 * - 404: returns {@code null} (handled by {@link OrganizationMembershipDecoder}).
 * - Network errors, 5xx or other HTTP errors: throws {@link ServiceUnavailableException} (HTTP 503).
 */
class OrganizationServiceErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        if (status == 404) {
            return null;
        }
        if (status >= 500) {
            return new ServiceUnavailableException("Organization service is unavailable (HTTP 503)");
        }
        return new ServiceUnavailableException("Organization service is unavailable (HTTP " + status + ")");
    }
}
