package soa;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EurekaServerConfigurationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment env;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Verify Eureka server test environment properties")
    void testEurekaConfigurationProperties() {
        assertThat(env.getProperty("spring.application.name")).isEqualTo("PayVault");
        assertThat(env.getProperty("eureka.client.register-with-eureka")).isEqualTo("false");
        assertThat(env.getProperty("eureka.client.fetch-registry")).isEqualTo("false");
        assertThat(env.getProperty("eureka.server.enable-self-preservation")).isEqualTo("false");
    }

    @Test
    @DisplayName("Verify Eureka Server marker configuration bean is registered")
    void testEurekaServerMarkerBeanPresent() {
        boolean hasMarker = applicationContext.containsBean("eurekaServerMarkerBean");
        assertThat(hasMarker).isTrue();
    }

    @Test
    @DisplayName("Verify Eureka Server dashboard / root endpoint responds")
    void testEurekaDashboardEndpoint() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Verify Actuator Health endpoint responds")
    void testActuatorHealthEndpoint() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
