package com.taskflow.organization.exception;

import com.taskflow.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(
        classes = GlobalExceptionHandlerIntegrationTest.TestApplication.class,
        properties = "taskflow.security.enabled=false")
@AutoConfigureMockMvc
class GlobalExceptionHandlerIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void sharedHandlerIsLoadedFromAutoConfiguration() {
        assertThat(applicationContext.getBeansWithAnnotation(RestControllerAdvice.class))
                .containsKey(GlobalExceptionHandler.class.getName());
    }

    @ParameterizedTest
    @MethodSource("organizationExceptions")
    void mapsOrganizationExceptionsToErrorResponse(
            String exceptionName, int expectedStatus, String expectedError, String expectedMessage) throws Exception {
        String path = "/probe/" + exceptionName;

        mockMvc.perform(get(path))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(expectedError))
                .andExpect(jsonPath("$.message").value(expectedMessage))
                .andExpect(jsonPath("$.path").value(path));
    }

    static Stream<Arguments> organizationExceptions() {
        return Stream.of(
                Arguments.of("organization-not-found", 404, "Not Found", "organization missing"),
                Arguments.of("not-org-member", 403, "Forbidden", "user is not a member"),
                Arguments.of("insufficient-role", 403, "Forbidden", "owner role required"),
                Arguments.of("last-owner", 422, "Unprocessable Entity", "organization must retain an owner"),
                Arguments.of("duplicate-member", 409, "Conflict", "member already exists"),
                Arguments.of("invitation-invalid", 422, "Unprocessable Entity", "invitation is invalid"),
                Arguments.of("invitation-expired", 422, "Unprocessable Entity", "invitation has expired"));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    @Import({ExceptionProbeController.class, TestSecurityConfiguration.class})
    static class TestApplication {
    }

    @RestController
    static class ExceptionProbeController {
        @GetMapping("/probe/{exceptionName}")
        void throwOrganizationException(@PathVariable("exceptionName") String exceptionName) {
            throw switch (exceptionName) {
                case "organization-not-found" -> new OrganizationNotFoundException("organization missing");
                case "not-org-member" -> new NotOrgMemberException("user is not a member");
                case "insufficient-role" -> new InsufficientOrgRoleException("owner role required");
                case "last-owner" -> new LastOwnerException("organization must retain an owner");
                case "duplicate-member" -> new DuplicateMemberException("member already exists");
                case "invitation-invalid" -> new InvitationInvalidException("invitation is invalid");
                case "invitation-expired" -> new InvitationExpiredException("invitation has expired");
                default -> new IllegalArgumentException("unknown exception case");
            };
        }
    }

    @TestConfiguration
    static class TestSecurityConfiguration {
        @Bean
        SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            return http.csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                    .build();
        }
    }
}
