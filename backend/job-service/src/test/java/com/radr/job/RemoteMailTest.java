package com.radr.job;
import com.radr.job.config.RemoteMailConfig;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class RemoteMailTest {
    @Test void retryUsesTheSameNotificationIdempotencyKey() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var bodies=new ArrayList<String>();var headers=new ArrayList<String>();
        server.createContext("/internal/emails",exchange->{bodies.add(new String(exchange.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));headers.add(exchange.getRequestHeaders().getFirst("X-Service-Key"));exchange.sendResponseHeaders(202,-1);exchange.close();});
        server.start();
        try {
            var mapper=new ObjectMapper();var sender=new RemoteMailConfig.QueuedMailSender(mapper,"http://127.0.0.1:"+server.getAddress().getPort(),"local-service-test-key-12345678901234567890");
            var message=new SimpleMailMessage();message.setTo("tester@example.com");message.setSubject("New job");message.setText("Engineer at Acme");
            sender.send(message);sender.send(message);
            assertEquals(mapper.readTree(bodies.get(0)).get("id"),mapper.readTree(bodies.get(1)).get("id"));assertEquals(64,mapper.readTree(bodies.getFirst()).get("id").asText().length());
            assertEquals("local-service-test-key-12345678901234567890",headers.getFirst());
        } finally {server.stop(0);}
    }
}
