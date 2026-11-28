package soa;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GatewayRouteConfigurationTest {

    @Autowired
    private Environment env;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Verify Auth Service route configuration in environment")
    void testAuthServiceRouteConfig() {
        String route0Id = env.getProperty("spring.cloud.gateway.server.webmvc.routes[0].id");
        String route0Uri = env.getProperty("spring.cloud.gateway.server.webmvc.routes[0].uri");
        String route0Predicate = env.getProperty("spring.cloud.gateway.server.webmvc.routes[0].predicates[0]");

        assertThat(route0Id).isEqualTo("auth-service");
        assertThat(route0Uri).isEqualTo("lb://AuthService1");
        assertThat(route0Predicate).isEqualTo("Path=/api/auth/**");
    }

    @Test
    @DisplayName("Verify Wallet Service route configuration in environment")
    void testWalletServiceRouteConfig() {
        String route1Id = env.getProperty("spring.cloud.gateway.server.webmvc.routes[1].id");
        String route1Uri = env.getProperty("spring.cloud.gateway.server.webmvc.routes[1].uri");
        String route1Predicate = env.getProperty("spring.cloud.gateway.server.webmvc.routes[1].predicates[0]");

        assertThat(route1Id).isEqualTo("wallet-service");
        assertThat(route1Uri).isEqualTo("lb://WalletService");
        assertThat(route1Predicate).isEqualTo("Path=/api/wallet/**");
    }

    @Test
    @DisplayName("Verify Transaction Service route configuration in environment")
    void testTransactionServiceRouteConfig() {
        String route2Id = env.getProperty("spring.cloud.gateway.server.webmvc.routes[2].id");
        String route2Uri = env.getProperty("spring.cloud.gateway.server.webmvc.routes[2].uri");
        String route2Predicate = env.getProperty("spring.cloud.gateway.server.webmvc.routes[2].predicates[0]");

        assertThat(route2Id).isEqualTo("transaction-service");
        assertThat(route2Uri).isEqualTo("lb://TransactionService");
        assertThat(route2Predicate).isEqualTo("Path=/api/transactions/**");
    }

    @Test
    @DisplayName("Verify Ledger Service route configuration in environment")
    void testLedgerServiceRouteConfig() {
        String route3Id = env.getProperty("spring.cloud.gateway.server.webmvc.routes[3].id");
        String route3Uri = env.getProperty("spring.cloud.gateway.server.webmvc.routes[3].uri");
        String route3Predicate0 = env.getProperty("spring.cloud.gateway.server.webmvc.routes[3].predicates[0]");
        String route3Predicate1 = env.getProperty("spring.cloud.gateway.server.webmvc.routes[3].predicates[1]");

        assertThat(route3Id).isEqualTo("ledger-service");
        assertThat(route3Uri).isEqualTo("lb://LedgerService");
        assertThat(route3Predicate0).isEqualTo("Path=/api/ledger/**");
        assertThat(route3Predicate1).isEqualTo("Method=GET");
    }

    @Test
    @DisplayName("Verify Actuator Health endpoint responds")
    void testActuatorHealthEndpoint() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
