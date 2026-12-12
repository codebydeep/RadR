package com.radr.job.scheduler;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.CompanyWatchRepository;
import com.radr.job.repository.WatchPostingRepository;
import com.radr.job.service.WatchService;


import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.slf4j.LoggerFactory;

@Component
public class WatchScheduler {
    private final CompanyWatchRepository watches;
    private final WatchPostingRepository postings;
    private final AccountRepository accounts;
    private final WatchService service;
    private final JavaMailSender mail;
    private final TransactionTemplate transaction;
    private final boolean mailEnabled;
    private final String from;
    public WatchScheduler(CompanyWatchRepository watches,WatchPostingRepository postings,AccountRepository accounts,WatchService service,JavaMailSender mail,
        PlatformTransactionManager manager,@Value("${radr.reminders-enabled:false}") boolean mailEnabled,@Value("${radr.mail-from}") String from) {
        this.watches=watches;this.postings=postings;this.accounts=accounts;this.service=service;this.mail=mail;
        this.transaction=new TransactionTemplate(manager);this.mailEnabled=mailEnabled;this.from=from;
    }
    @Scheduled(fixedDelayString="${radr.watch-scan-ms:60000}",initialDelayString="${radr.watch-initial-delay-ms:60000}")
    public void tick() {
        for(var watch:watches.findTop100ByEnabledTrueAndNextCheckAtLessThanEqualOrderByNextCheckAtAsc(Instant.now())) {
            try { service.sync(watch.id,watch.ownerId,true); }
            catch(Exception e) { LoggerFactory.getLogger(getClass()).warn("Watch sync failed for {}",watch.id); }
        }
        if(!mailEnabled) return;
        for(var pending:postings.findByAlertPendingTrue()) {
            try { transaction.executeWithoutResult(status->{
                var watch=watches.lockById(pending.watchId).orElse(null);
                var posting=postings.findById(pending.id).orElse(null);
                if(watch==null || posting==null || !posting.alertPending || !watch.enabled || !watch.emailAlerts) return;
                var account=accounts.findById(watch.ownerId).orElse(null);
                if(account==null || !account.emailReminders) return;
                var message=new SimpleMailMessage();message.setFrom(from);message.setTo(account.email);
                message.setSubject("RadR: New job at "+watch.company);
                message.setText(posting.role+"\n"+posting.applyUrl+"\n\nSaved to your RadR opportunities. Verify details on the official career page.");
                mail.send(message);posting.alertPending=false;postings.save(posting);
            }); } catch(Exception e) { LoggerFactory.getLogger(getClass()).warn("New-job email failed for posting {}",pending.id); }
        }
    }
}
