package com.taskflow.project.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.Decoder;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;

/**
 * Decoder for Organization Service responses.
 * <p>
 * - 404: returns {@code null} instead of throwing an error.
 * <p>
 * - 2xx: maps the response body to {@link com.taskflow.project.dto.OrgMembership}.
 */
class OrganizationMembershipDecoder implements Decoder {

    private final ObjectMapper objectMapper;

    OrganizationMembershipDecoder(ObjectMapper objectMapper) {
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
                return objectMapper.readValue(in, com.taskflow.project.dto.OrgMembership.class);
            }
        }
        return null;
    }
}
