package com.radr.job;
import com.radr.job.entity.Account;
import com.radr.job.entity.Job;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.JobRepository;
import com.radr.job.scheduler.ReminderScheduler;


import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import java.time.Instant;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class ReminderSchedulerTest {
    @Test void marksSuccessfulDeliveryAndLeavesFailedDeliveryRetryable() {
        var jobs=mock(JobRepository.class); var accounts=mock(AccountRepository.class); var mail=mock(JavaMailSender.class);
        var account=new Account(); account.email="test@example.com";
        var job=new Job(); job.id=1L; job.ownerId=2L; job.company="Acme"; job.role="Engineer";
        job.applyUrl="https://example.com/jobs"; job.deadline=Instant.now().plusSeconds(3600);
        when(jobs.findTop100ByStatusAndReminderSentAtIsNullAndDeadlineBetweenOrderByDeadlineAsc(eq(Job.Status.SAVED),any(),any())).thenReturn(List.of(job));
        when(accounts.findById(2L)).thenReturn(Optional.of(account));
        var scheduler=new ReminderScheduler(jobs,accounts,mail,"noreply@example.com");
        doThrow(new MailSendException("offline")).when(mail).send(any(SimpleMailMessage.class));
        scheduler.send(); assertNull(job.reminderSentAt); verify(jobs,never()).save(any());
        doNothing().when(mail).send(any(SimpleMailMessage.class));
        scheduler.send(); assertNotNull(job.reminderSentAt); verify(jobs).save(job);
    }
    @Test void respectsEmailOptOut() {
        var jobs=mock(JobRepository.class); var accounts=mock(AccountRepository.class); var mail=mock(JavaMailSender.class);
        var account=new Account(); account.emailReminders=false;
        var job=new Job(); job.ownerId=2L;
        when(jobs.findTop100ByStatusAndReminderSentAtIsNullAndDeadlineBetweenOrderByDeadlineAsc(eq(Job.Status.SAVED),any(),any())).thenReturn(List.of(job));
        when(accounts.findById(2L)).thenReturn(Optional.of(account));
        new ReminderScheduler(jobs,accounts,mail,"noreply@example.com").send();
        verifyNoInteractions(mail); verify(jobs,never()).save(any());
    }
}
