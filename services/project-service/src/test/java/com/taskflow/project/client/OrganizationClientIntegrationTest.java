package com.taskflow.project.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.gateway.OrganizationGateway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Optional;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end test của OrganizationClient qua WireMock (tập lệnh bên ngoài).
 *
 * <p>Sử dụng port cố định 18082 để tránh mâu thuẫn giữa port của WireMockServer
 * và property {@code organization-service.url} đã đặt ở {@link org.springframework.test.context.TestPropertySource}
 * (hoặc được giải quyết trong lúc Spring context khởi tạo).</p>
 */
@SpringBootTest(
        properties = {
                "organization-service.url=http://localhost:18082",
                "spring.cloud.openfeign.client.config.organization-service.connectTimeout=2000",
                "spring.cloud.openfeign.client.config.organization-service.readTimeout=3000"
        }
)
class OrganizationClientIntegrationTest {

    private static final String ORG_ID = "550e8400-e29b-41d4-a716-446655440000";
    private static final String USER_ID = "550e8400-e29b-41d4-a716-446655440001";
    private static final int WIREMOCK_PORT = 18082;

    private static WireMockServer wireMockServer;

    @Autowired
    private OrganizationGateway organizationGateway;

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.options().port(WIREMOCK_PORT));
        wireMockServer.start();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    private StubMapping stub(String path, int status, String body) {
        return wireMockServer.stubFor(
                get(urlPathEqualTo(path))
                        .willReturn(aResponse()
                                .withStatus(status)
                                .withHeader("Content-Type", "application/json")
                                .withBody(body)));
    }

    @Test
    void getMember_whenMemberExists_returnsOrgMembership() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                200,
                "{\"organizationId\":\"" + ORG_ID + "\",\"userId\":\"" + USER_ID + "\",\"role\":\"ADMIN\",\"status\":\"ACTIVE\"}");

        Optional<OrgMembership> result = organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID));

        assertThat(result).isPresent();
        assertThat(result.get().role()).isEqualTo("ADMIN");
        assertThat(result.get().status()).isEqualTo("ACTIVE");
    }

    @Test
    void getMember_whenMemberNotExist_returnsEmpty() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                404,
                "{\"timestamp\":0,\"status\":404,\"error\":\"Not Found\",\"message\":\"Not Found\",\"path\":\"/internal/organizations/\" + ORG_ID + \"/members/\" + USER_ID}");

        Optional<OrgMembership> result = organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID));

        assertThat(result).isEmpty();
    }

    @Test
    void getMember_whenService500_throwsServiceUnavailable() {
        stub("/internal/organizations/" + ORG_ID + "/members/" + USER_ID,
                500,
                "{\"timestamp\":0,\"status\":500,\"error\":\"Internal Server Error\",\"message\":\"boom\",\"path\":\"/internal/organizations/xyz\"}");

        assertThatThrownBy(() -> organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID)))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void getMember_whenTimeout_throwsServiceUnavailable() {
        // Deliberately delay response more than readTimeout (3 giây).
        wireMockServer.stubFor(
                get(urlPathEqualTo("/internal/organizations/" + ORG_ID + "/members/" + USER_ID))
                        .willReturn(aResponse()
                                .withStatus(200)
                                .withFixedDelay(5000)));

        assertThatThrownBy(() -> organizationGateway.getMember(UUID.fromString(ORG_ID), UUID.fromString(USER_ID)))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}
