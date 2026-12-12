package com.radr.job.scheduler;
import com.radr.job.entity.Job;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.JobRepository;


import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.slf4j.LoggerFactory;

@Component
@ConditionalOnProperty(name="radr.reminders-enabled", havingValue="true")
public class ReminderScheduler {
    private final JobRepository jobs;
    private final AccountRepository accounts;
    private final JavaMailSender mail;
    private final String from;
    public ReminderScheduler(JobRepository jobs,AccountRepository accounts,JavaMailSender mail,@Value("${radr.mail-from}") String from) {
        this.jobs=jobs; this.accounts=accounts; this.mail=mail; this.from=from;
    }
    @Scheduled(fixedDelayString="${radr.reminder-interval-ms:60000}")
    public void send() {
        var now=Instant.now();
        for(var job:jobs.findTop100ByStatusAndReminderSentAtIsNullAndDeadlineBetweenOrderByDeadlineAsc(Job.Status.SAVED,now,now.plus(24,ChronoUnit.HOURS))) {
            var account=accounts.findById(job.ownerId).orElse(null);
            if(account==null || !account.emailReminders) continue;
            try {
                var message=new SimpleMailMessage(); message.setFrom(from); message.setTo(account.email);
                message.setSubject("RadR: deadline approaching for "+job.company);
                message.setText(job.role+" at "+job.company+" closes at "+job.deadline+" (UTC). Verify and apply: "+job.applyUrl);
                mail.send(message); job.reminderSentAt=Instant.now(); jobs.save(job);
            } catch(Exception e) { LoggerFactory.getLogger(getClass()).warn("Reminder delivery failed for job {}",job.id); }
        }
    }
}
