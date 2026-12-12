package com.radr.fetcher;



import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties="radr.service-key=local-service-test-key-12345678901234567890")
@AutoConfigureMockMvc
class InternalSecurityTest {
    @Autowired MockMvc mvc;
    @Test void privateFeedEndpointRequiresServiceKey() throws Exception {
        mvc.perform(post("/internal/snapshot").contentType("application/json").content("{\"careersUrl\":\"https://jobs.lever.co/acme\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/snapshot").header("X-Service-Key","wrong").contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
