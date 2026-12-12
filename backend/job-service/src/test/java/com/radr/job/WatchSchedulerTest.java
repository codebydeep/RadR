package com.radr.job;
import com.radr.job.entity.Account;
import com.radr.job.entity.CompanyWatch;
import com.radr.job.entity.WatchPosting;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.CompanyWatchRepository;
import com.radr.job.repository.WatchPostingRepository;
import com.radr.job.service.WatchService;
import com.radr.job.scheduler.WatchScheduler;


import org.junit.jupiter.api.Test;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class WatchSchedulerTest {
    @Test void newJobMailRetriesFailuresAndMarksSuccess() {
        var watches=mock(CompanyWatchRepository.class);var postings=mock(WatchPostingRepository.class);
        var accounts=mock(AccountRepository.class);var service=mock(WatchService.class);var mail=mock(JavaMailSender.class);
        var manager=mock(PlatformTransactionManager.class);when(manager.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        var watch=new CompanyWatch();watch.id=1L;watch.ownerId=2L;watch.company="acme";
        var posting=new WatchPosting();posting.id=3L;posting.watchId=1L;posting.role="Engineer";posting.applyUrl="https://jobs.lever.co/acme/job";posting.alertPending=true;
        var account=new Account();account.email="watch@example.com";
        when(postings.findByAlertPendingTrue()).thenReturn(List.of(posting));when(watches.lockById(1L)).thenReturn(Optional.of(watch));
        when(postings.findById(3L)).thenReturn(Optional.of(posting));when(accounts.findById(2L)).thenReturn(Optional.of(account));
        var scheduler=new WatchScheduler(watches,postings,accounts,service,mail,manager,true,"noreply@example.com");
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        scheduler.tick();assertTrue(posting.alertPending);verify(postings,never()).save(any());
        doNothing().when(mail).send(any(SimpleMailMessage.class));scheduler.tick();assertFalse(posting.alertPending);verify(postings).save(posting);
        scheduler.tick();verify(mail,times(2)).send(any(SimpleMailMessage.class));
    }
}
