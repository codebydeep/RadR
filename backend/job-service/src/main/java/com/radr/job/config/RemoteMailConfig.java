package com.radr.job.config;


import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.*;
import org.springframework.mail.javamail.*;

@Configuration
@ConditionalOnProperty(name="radr.notification-mode",havingValue="remote")
public class RemoteMailConfig {
    @Bean @Primary
    JavaMailSender remoteMailSender(ObjectMapper mapper,@Value("${radr.notification-url}") String endpoint,@Value("${radr.service-key}") String key) {
        return new QueuedMailSender(mapper,endpoint,key);
    }
    public static class QueuedMailSender extends JavaMailSenderImpl {
        private final ObjectMapper mapper;private final String endpoint;private final String key;
        private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        public QueuedMailSender(ObjectMapper mapper,String endpoint,String key) {
            if(key.length()<32) throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 characters");
            this.mapper=mapper;this.endpoint=endpoint;this.key=key;
        }
        @Override public void send(SimpleMailMessage message) throws MailException { send(new SimpleMailMessage[]{message}); }
        @Override public void send(SimpleMailMessage... messages) throws MailException {
            for(var message:messages) {
                if(message.getTo()==null || message.getSubject()==null || message.getText()==null) throw new MailSendException("Incomplete email");
                for(String recipient:message.getTo()) {
                    try {
                        String id=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((recipient+"\n"+message.getSubject()+"\n"+message.getText()).getBytes(StandardCharsets.UTF_8)));
                        String json=mapper.writeValueAsString(Map.of("id",id,"recipient",recipient,"subject",message.getSubject(),"body",message.getText()));
                        var request=HttpRequest.newBuilder(URI.create(endpoint+"/internal/emails")).timeout(Duration.ofSeconds(10))
                            .header("X-Service-Key",key).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
                        var response=http.send(request,HttpResponse.BodyHandlers.discarding());
                        if(response.statusCode()!=202 && response.statusCode()!=200) throw new MailSendException("Notification queue unavailable");
                    } catch(InterruptedException e) {Thread.currentThread().interrupt();throw new MailSendException("Notification request interrupted");}
                    catch(MailException e) {throw e;}
                    catch(Exception e) {throw new MailSendException("Could not enqueue notification");}
                }
            }
        }
    }
}
