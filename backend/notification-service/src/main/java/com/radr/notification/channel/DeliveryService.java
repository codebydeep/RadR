package com.radr.notification.channel;
import com.radr.notification.repository.EmailRepository;

import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@Service
public class DeliveryService {
    private final EmailRepository repository;private final JavaMailSender mail;private final String from;
    public DeliveryService(EmailRepository repository,JavaMailSender mail,@Value("${radr.mail-from}") String from) {this.repository=repository;this.mail=mail;this.from=from;}
    @Transactional
    public void deliver(String id) {
        var email=repository.lockById(id).orElse(null);
        if(email==null || email.deliveredAt!=null || email.nextAttemptAt.isAfter(Instant.now())) return;
        email.attempts++;
        try {
            var message=new SimpleMailMessage();message.setFrom(from);message.setTo(email.recipient);message.setSubject(email.subject);message.setText(email.body);
            mail.send(message);email.deliveredAt=Instant.now();email.lastError=null;
        } catch(Exception e) {
            email.lastError="SMTP delivery failed; queued for retry";
            email.nextAttemptAt=Instant.now().plusSeconds(Math.min(3600,30L*(1L<<Math.min(7,email.attempts-1))));
        }
        repository.save(email);
    }
}
