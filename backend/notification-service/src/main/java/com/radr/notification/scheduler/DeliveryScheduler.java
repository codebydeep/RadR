package com.radr.notification.scheduler;
import com.radr.notification.repository.EmailRepository;
import com.radr.notification.channel.DeliveryService;

import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.LoggerFactory;
@Component
public class DeliveryScheduler {
    private final EmailRepository repository;private final DeliveryService delivery;
    public DeliveryScheduler(EmailRepository repository,DeliveryService delivery) {this.repository=repository;this.delivery=delivery;}
    @Scheduled(fixedDelayString="${radr.delivery-scan-ms:10000}",initialDelayString="${radr.delivery-initial-delay-ms:10000}")
    public void run() {
        for(var email:repository.findTop100ByDeliveredAtIsNullAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(Instant.now())) {
            try {delivery.deliver(email.id);}catch(Exception e){LoggerFactory.getLogger(getClass()).warn("Queued email could not be processed");}
        }
    }
}
