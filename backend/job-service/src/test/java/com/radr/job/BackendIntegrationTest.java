package com.radr.job;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:testdb;MODE=MySQL","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class BackendIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    MockHttpSession signup(String email) throws Exception {
        return (MockHttpSession)mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json")
            .content("{\"email\":\""+email+"\",\"password\":\"safe-password-123\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn().getRequest().getSession();
    }
    @Test void userIsolationAndJobLifecycle() throws Exception {
        var alice=signup("alice@example.com"); var bob=signup("bob@example.com");
        var result=mvc.perform(post("/api/jobs").session(alice).with(csrf()).contentType("application/json")
            .content("{\"company\":\"Acme\",\"role\":\"Java Engineer\",\"applyUrl\":\"https://example.com/careers\",\"requiredSkills\":\"Java, SQL\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SAVED")).andReturn();
        var id=mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/jobs/"+id).session(bob)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/jobs/"+id).session(bob).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/jobs").session(bob)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/jobs/"+id+"/eligibility").session(alice)).andExpect(jsonPath("$.missingSkills.length()").value(2));
        mvc.perform(patch("/api/jobs/"+id+"/status").session(alice).with(csrf()).contentType("application/json").content("{\"status\":\"APPLIED\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPLIED"));
        mvc.perform(get("/api/dashboard").session(alice)).andExpect(jsonPath("$.byStatus.APPLIED").value(1));
        mvc.perform(delete("/api/jobs/"+id).session(alice).with(csrf())).andExpect(status().isNoContent());
    }
    @Test void authenticationValidationAndCsrf() throws Exception {
        mvc.perform(get("/api/jobs")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/signup").contentType("application/json").content("{}" )).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content("{\"email\":\"bad\",\"password\":\"tiny\"}"))
            .andExpect(status().isBadRequest());
        signup("login@example.com");
        mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content("{\"email\":\"login@example.com\",\"password\":\"wrong-password\"}"))
            .andExpect(status().isUnauthorized());
        var session=(MockHttpSession)mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
            .content("{\"email\":\"login@example.com\",\"password\":\"safe-password-123\"}"))
            .andExpect(status().isOk()).andReturn().getRequest().getSession();
        mvc.perform(get("/api/profile").session(session)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
    }
}
