package com.radr.job.service;
import com.radr.job.entity.Job;
import com.radr.job.entity.CompanyWatch;
import com.radr.job.entity.WatchPosting;
import com.radr.job.repository.JobRepository;
import com.radr.job.repository.CompanyWatchRepository;
import com.radr.job.repository.WatchPostingRepository;
import com.radr.job.client.CareersClient;


import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WatchService {
    private final CompanyWatchRepository watches;
    private final WatchPostingRepository postings;
    private final JobRepository jobs;
    private final CareersClient lever;
    public WatchService(CompanyWatchRepository watches,WatchPostingRepository postings,JobRepository jobs,CareersClient lever) {
        this.watches=watches; this.postings=postings; this.jobs=jobs; this.lever=lever;
    }
    @Transactional
    public CompanyWatch create(Long ownerId,String url,boolean emailAlerts) {
        CareersClient.Board board;
        try { board=CareersClient.board(url); } catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,e.getMessage()); }
        if(watches.countByOwnerId(ownerId)>=20) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Maximum 20 companies per account");
        if(watches.existsByOwnerIdAndCareersUrl(ownerId,board.url())) throw new ResponseStatusException(HttpStatus.CONFLICT,"You already watch this company");
        var watch=new CompanyWatch(); watch.ownerId=ownerId; watch.careersUrl=board.url(); watch.company=board.slug(); watch.provider=board.provider(); watch.emailAlerts=emailAlerts;
        watches.saveAndFlush(watch);
        return importSnapshot(watch);
    }
    @Transactional
    public CompanyWatch sync(Long id,Long ownerId,boolean scheduled) {
        var watch=owned(id,ownerId);
        if(!watch.enabled || (scheduled && watch.nextCheckAt.isAfter(Instant.now()))) return watch;
        return importSnapshot(watch);
    }
    private CompanyWatch importSnapshot(CompanyWatch watch) {
        List<CareersClient.Posting> snapshot;
        try { snapshot=lever.fetch(watch.careersUrl); }
        catch(Exception e) {
            watch.lastError=e.getMessage()==null?"Company check failed":e.getMessage().substring(0,Math.min(250,e.getMessage().length()));
            watch.lastCheckedAt=Instant.now(); watch.nextCheckAt=Instant.now().plus(6,ChronoUnit.HOURS);
            return watches.save(watch);
        }
        var known=new HashSet<String>(); postings.findByWatchId(watch.id).forEach(p->known.add(p.externalId));
        int added=0;
        for(var item:snapshot) {
            if(known.contains(item.id())) {
                jobs.findFirstByOwnerIdAndApplyUrl(watch.ownerId,item.url()).filter(j->watch.provider.equals(j.sourceProvider)).ifPresent(job->{
                    job.role=item.role();job.location=item.location();job.description=item.description();job.department=item.department();
                    job.employmentType=item.employmentType();job.publishedAt=item.publishedAt();
                    if(item.deadline()!=null && !Objects.equals(item.deadline(),job.sourceDeadline)) {
                        if(Objects.equals(job.deadline,job.sourceDeadline)) {job.deadline=item.deadline();job.reminderSentAt=null;}
                        job.sourceDeadline=item.deadline();
                    }
                    jobs.save(job);
                });
                continue;
            }
            if(jobs.findFirstByOwnerIdAndApplyUrl(watch.ownerId,item.url()).isEmpty()) {
                var job=new Job(); job.ownerId=watch.ownerId; job.company=watch.company; job.role=item.role();
                job.location=item.location(); job.applyUrl=item.url(); job.notes="Imported from company watchlist: "+watch.careersUrl;
                job.description=item.description(); job.employmentType=item.employmentType(); job.department=item.department();
                job.publishedAt=item.publishedAt(); job.deadline=item.deadline(); job.sourceDeadline=item.deadline(); job.sourceProvider=watch.provider;
                jobs.save(job);
            }
            var posting=new WatchPosting(); posting.watchId=watch.id; posting.externalId=item.id(); posting.role=item.role(); posting.applyUrl=item.url();
            posting.alertPending=watch.initialized && watch.emailAlerts;
            postings.save(posting); added++;
        }
        watch.lastNewCount=watch.initialized?added:0;
        watch.totalSeen=known.size()+added; watch.initialized=true; watch.lastError=null;
        watch.lastCheckedAt=Instant.now(); watch.nextCheckAt=Instant.now().plus(6,ChronoUnit.HOURS);
        return watches.save(watch);
    }
    public CompanyWatch owned(Long id,Long ownerId) {
        return watches.lockById(id).filter(w->w.ownerId.equals(ownerId)).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Company watch not found"));
    }
    @Transactional
    public CompanyWatch settings(Long id,Long ownerId,boolean enabled,boolean alerts) {
        var watch=owned(id,ownerId); watch.enabled=enabled; watch.emailAlerts=alerts;
        if(!alerts) postings.findByWatchId(id).stream().filter(p->p.alertPending).forEach(p->{p.alertPending=false;postings.save(p);});
        return watches.save(watch);
    }
    @Transactional
    public void delete(Long id,Long ownerId) { var watch=owned(id,ownerId); postings.deleteByWatchId(id); watches.delete(watch); }
}
