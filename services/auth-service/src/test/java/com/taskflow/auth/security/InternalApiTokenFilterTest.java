package com.taskflow.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InternalApiTokenFilterTest {
    @Test
    void rejectsRequestsWithoutInternalToken() throws Exception {
        InternalApiTokenFilter filter = new InternalApiTokenFilter("configured-secret",
                new ObjectMapper().registerModule(new JavaTimeModule()));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/users/1/platform-role");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
    }
}
