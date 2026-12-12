package com.radr.job;
import com.radr.job.entity.Account;
import com.radr.job.entity.Job;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.JobRepository;
import com.radr.job.repository.CompanyWatchRepository;
import com.radr.job.repository.WatchPostingRepository;
import com.radr.job.service.WatchService;
import com.radr.job.client.CareersClient;


import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:watchtest;MODE=MySQL","spring.jpa.hibernate.ddl-auto=create-drop","radr.watch-initial-delay-ms=3600000"})
@AutoConfigureMockMvc
class WatchIntegrationTest {
    @Autowired WatchService service;
    @Autowired CompanyWatchRepository watches;
    @Autowired WatchPostingRepository postings;
    @Autowired JobRepository jobs;
    @Autowired AccountRepository accounts;
    @Autowired MockMvc mvc;
    @MockitoBean CareersClient lever;
    Long owner;
    CareersClient.Posting posting(String id) { return new CareersClient.Posting(id,"Engineer "+id,"https://jobs.lever.co/acme/"+id,"Remote"); }
    @BeforeEach void setup() {
        postings.deleteAll(); watches.deleteAll(); jobs.deleteAll(); accounts.deleteAll();
        var account=new Account();account.email="watch@example.com";account.passwordHash="test";owner=accounts.save(account).id;
    }
    @Test void baselineIsSilentAndOnlyUnseenIdsAlertEvenAfterJobDeletion() {
        doReturn(List.of(posting("one"))).when(lever).fetch(any());
        var watch=service.create(owner,"https://jobs.lever.co/acme/",true);
        assertTrue(watch.initialized);assertEquals(1,watch.totalSeen);assertEquals(0,watch.lastNewCount);
        assertTrue(postings.findByAlertPendingTrue().isEmpty());assertEquals(1,jobs.count());
        jobs.deleteAll();
        when(lever.fetch(any())).thenReturn(List.of(posting("one"),posting("two")));
        watch=service.sync(watch.id,owner,false);
        assertEquals(2,watch.totalSeen);assertEquals(1,watch.lastNewCount);assertEquals(1,jobs.count());
        assertEquals("two",postings.findByAlertPendingTrue().getFirst().externalId);
        service.sync(watch.id,owner,false);assertEquals(2,postings.count());assertEquals(1,jobs.count());
        service.settings(watch.id,owner,true,false);assertTrue(postings.findByAlertPendingTrue().isEmpty());
        service.delete(watch.id,owner);assertEquals(0,postings.count());assertEquals(1,jobs.count());
    }
    @Test void failedInitialCheckDoesNotBecomeAnAlertingBaseline() {
        when(lever.fetch(any())).thenThrow(new IllegalStateException("Provider unavailable"));
        var watch=service.create(owner,"https://jobs.lever.co/acme",true);
        assertFalse(watch.initialized);assertNotNull(watch.lastError);assertEquals(0,jobs.count());
        doReturn(List.of(posting("one"))).when(lever).fetch(any());
        watch=service.sync(watch.id,owner,false);
        assertTrue(watch.initialized);assertNull(watch.lastError);assertTrue(postings.findByAlertPendingTrue().isEmpty());
    }
    @Test void ownerIsolationAndInvalidBoardValidation() throws Exception {
        when(lever.fetch(any())).thenReturn(List.of());
        var watch=service.create(owner,"https://jobs.lever.co/acme",true);
        mvc.perform(post("/api/watchlist/"+watch.id+"/sync").with(user("999999")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/watchlist/"+watch.id).with(user("999999")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/api/watchlist").with(user(owner.toString())).with(csrf()).contentType("application/json").content("{\"careersUrl\":\"http://localhost/private\",\"emailAlerts\":true}"))
            .andExpect(status().isBadRequest());
        assertEquals("WEBSITE",CareersClient.board("https://careers.cisco.com/global/en/home").provider());
        assertThrows(IllegalArgumentException.class,()->CareersClient.board("https://jobs.lever.co/acme/job-id"));
        assertTrue(CareersClient.board("https://jobs.eu.lever.co/acme").eu());
    }
    @Test void scheduledChecksRespectSixHourDueTimeAndPause() {
        doReturn(List.of(posting("one"))).when(lever).fetch(any());
        var watch=service.create(owner,"https://jobs.lever.co/acme",true);
        reset(lever);
        service.sync(watch.id,owner,true);verifyNoInteractions(lever);
        service.settings(watch.id,owner,false,true);
        service.sync(watch.id,owner,false);verifyNoInteractions(lever);
    }
    @Test void importsAndRefreshesDetailsWithoutProfileAndPreservesManualDeadline() {
        var closing=java.time.Instant.parse("2027-01-01T00:00:00Z");
        var item=new CareersClient.Posting("details","Engineer","https://jobs.lever.co/acme/details","Remote","Build APIs","FullTime","Platform",null,closing);
        doReturn(List.of(item)).when(lever).fetch(any());
        var watch=service.create(owner,"jobs.lever.co/acme",true);
        var job=jobs.findByOwnerId(owner).getFirst();
        assertEquals("Build APIs",job.description);assertEquals(closing,job.deadline);assertEquals("LEVER",job.sourceProvider);
        assertTrue(accounts.findById(owner).orElseThrow().degree.isEmpty());
        var manual=closing.plusSeconds(3600);job.deadline=manual;job.status=Job.Status.APPLIED;jobs.save(job);
        doReturn(List.of(new CareersClient.Posting("details","Senior Engineer",item.url(),"London","Updated description","FullTime","Platform",null,closing.plusSeconds(86400)))).when(lever).fetch(any());
        service.sync(watch.id,owner,false);
        job=jobs.findByOwnerId(owner).getFirst();assertEquals("Senior Engineer",job.role);assertEquals(manual,job.deadline);assertEquals(Job.Status.APPLIED,job.status);
        assertTrue(postings.findByAlertPendingTrue().isEmpty());
        assertEquals("GREENHOUSE",CareersClient.board("boards.greenhouse.io/acme").provider());
        assertEquals("ASHBY",CareersClient.board("https://jobs.ashbyhq.com/acme").provider());
    }
}
