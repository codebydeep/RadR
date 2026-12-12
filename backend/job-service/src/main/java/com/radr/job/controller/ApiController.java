package com.radr.job.controller;
import com.radr.job.dto.Requests.*;
import com.radr.job.entity.Account;
import com.radr.job.entity.Job;
import com.radr.job.repository.AccountRepository;
import com.radr.job.repository.JobRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.*;
import java.security.Principal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class ApiController {


    private final AccountRepository accounts;
    private final JobRepository jobs;
    public ApiController(AccountRepository accounts, JobRepository jobs) { this.accounts = accounts; this.jobs = jobs; }
    private Long owner(Principal p) { return Long.valueOf(p.getName()); }
    private Account account(Principal p) { return accounts.findById(owner(p)).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)); }
    private Job job(Long id, Principal p) { return jobs.findByIdAndOwnerId(id, owner(p)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Job not found")); }
    @GetMapping("/profile") Account profile(Principal p) { return account(p); }
    @PutMapping("/profile") Account profile(@Valid @RequestBody Profile input, Principal p) {
        var a = account(p); a.degree=input.degree(); a.batch=input.batch(); a.skills=input.skills();
        a.preferredLocation=input.preferredLocation(); a.emailReminders=input.emailReminders(); return accounts.save(a);
    }
    @GetMapping("/jobs") Page<Job> list(@RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size, Principal p) {
        if (page<0 || size<1 || size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid pagination");
        return jobs.findByOwnerId(owner(p), PageRequest.of(page,size,Sort.by("createdAt").descending()));
    }
    @GetMapping("/jobs/{id}") Job get(@PathVariable Long id, Principal p) { return job(id,p); }
    @PostMapping("/jobs") @ResponseStatus(HttpStatus.CREATED) Job create(@Valid @RequestBody Job input, Principal p) {
        input.id=null; input.ownerId=owner(p); input.status=Job.Status.SAVED; input.createdAt=Instant.now(); input.reminderSentAt=null;
        return jobs.save(input);
    }
    @PutMapping("/jobs/{id}") Job update(@PathVariable Long id, @Valid @RequestBody Job input, Principal p) {
        var existing=job(id,p); input.id=existing.id; input.ownerId=existing.ownerId;
        input.status=existing.status; input.createdAt=existing.createdAt;
        input.description=existing.description; input.employmentType=existing.employmentType;
        input.department=existing.department; input.publishedAt=existing.publishedAt; input.sourceProvider=existing.sourceProvider;
        input.sourceDeadline=existing.sourceDeadline;
        input.reminderSentAt=Objects.equals(input.deadline,existing.deadline)?existing.reminderSentAt:null;
        return jobs.save(input);
    }
    @PatchMapping("/jobs/{id}/status") Job status(@PathVariable Long id,@Valid @RequestBody StatusUpdate input,Principal p) {
        var j=job(id,p); j.status=input.status(); return jobs.save(j);
    }
    @DeleteMapping("/jobs/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void delete(@PathVariable Long id,Principal p) { jobs.delete(job(id,p)); }
    static Set<String> values(String text) {
        if (text==null || text.isBlank()) return Set.of();
        return Arrays.stream(text.split(",")).map(String::trim).map(s->s.toLowerCase(Locale.ROOT)).filter(s->!s.isEmpty()).collect(Collectors.toCollection(TreeSet::new));
    }
    @GetMapping("/jobs/{id}/eligibility") Map<String,Object> eligibility(@PathVariable Long id,Principal p) {
        var j=job(id,p); var a=account(p); var missing=new TreeSet<>(values(j.requiredSkills)); missing.removeAll(values(a.skills));
        var reasons=new ArrayList<String>(); var unknown=new ArrayList<String>();
        var degrees=values(j.eligibleDegrees);
        if(degrees.isEmpty()) unknown.add("Degree requirements unavailable");
        else if(a.degree.isBlank()) unknown.add("Profile degree missing");
        else if(!degrees.contains(a.degree.trim().toLowerCase(Locale.ROOT))) reasons.add("Degree does not match");
        if(j.eligibleBatch==null) unknown.add("Batch requirements unavailable");
        else if(a.batch==null) unknown.add("Profile batch missing");
        else if(!j.eligibleBatch.equals(a.batch)) reasons.add("Batch does not match");
        if(!missing.isEmpty()) reasons.add("Required skills missing");
        if(values(j.requiredSkills).isEmpty()) unknown.add("Skill requirements unavailable");
        return Map.of("result", !reasons.isEmpty()?"NOT_MATCHED":unknown.isEmpty()?"MATCHED":"UNKNOWN", "missingSkills",missing,"reasons",reasons,"uncertainties",unknown,
            "note","Rule-based guidance; verify eligibility on the official career page");
    }
    @GetMapping("/dashboard") Map<String,Object> dashboard(Principal p) {
        var all=jobs.findByOwnerId(owner(p)); var now=Instant.now();
        var counts=new EnumMap<Job.Status,Long>(Job.Status.class);
        for(var s:Job.Status.values()) counts.put(s,all.stream().filter(j->j.status==s).count());
        var upcoming=all.stream().filter(j->j.status==Job.Status.SAVED && j.deadline!=null && !j.deadline.isBefore(now) && j.deadline.isBefore(now.plus(7,ChronoUnit.DAYS)))
            .sorted(Comparator.comparing(j->j.deadline)).limit(20).toList();
        return Map.of("total",all.size(),"byStatus",counts,"upcomingDeadlines",upcoming);
    }
}
