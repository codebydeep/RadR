package com.radr.notification;
import com.radr.notification.repository.EmailRepository;
import com.radr.notification.channel.DeliveryService;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import java.time.Instant;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties={"radr.service-key=local-service-test-key-12345678901234567890","spring.datasource.url=jdbc:h2:mem:mailtest","spring.jpa.hibernate.ddl-auto=create-drop","radr.delivery-initial-delay-ms=3600000","management.health.mail.enabled=false"})
@AutoConfigureMockMvc
class NotificationIntegrationTest {
    static final String KEY="local-service-test-key-12345678901234567890";
    static final String ID="a".repeat(64);
    static final String BODY="{\"id\":\""+ID+"\",\"recipient\":\"tester@example.com\",\"subject\":\"New job\",\"body\":\"Engineer at Acme\"}";
    @Autowired MockMvc mvc;
    @Autowired EmailRepository repository;
    @Autowired DeliveryService service;
    @MockitoBean JavaMailSender mail;
    @BeforeEach void setup() {repository.deleteAll();}
    @Test void authenticatesAndDeduplicatesEnqueue() throws Exception {
        mvc.perform(post("/internal/emails").contentType("application/json").content(BODY)).andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/emails").header("X-Service-Key",KEY).contentType("application/json").content(BODY)).andExpect(status().isAccepted());
        mvc.perform(post("/internal/emails").header("X-Service-Key",KEY).contentType("application/json").content(BODY)).andExpect(status().isOk());
        mvc.perform(post("/internal/emails").header("X-Service-Key",KEY).contentType("application/json").content(BODY.replace("New job","Other subject"))).andExpect(status().isConflict());
        assertEquals(1,repository.count());
    }
    @Test void retriesSmtpFailureWithoutLosingQueuedEmail() throws Exception {
        mvc.perform(post("/internal/emails").header("X-Service-Key",KEY).contentType("application/json").content(BODY)).andExpect(status().isAccepted());
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));service.deliver(ID);
        var email=repository.findById(ID).orElseThrow();assertNull(email.deliveredAt);assertEquals(1,email.attempts);assertNotNull(email.lastError);
        email.nextAttemptAt=Instant.now().minusSeconds(1);repository.save(email);
        doNothing().when(mail).send(any(SimpleMailMessage.class));service.deliver(ID);service.deliver(ID);
        email=repository.findById(ID).orElseThrow();assertNotNull(email.deliveredAt);assertEquals(2,email.attempts);verify(mail,times(2)).send(any(SimpleMailMessage.class));
    }
}
