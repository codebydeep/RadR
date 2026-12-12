package com.radr.job.controller;
import com.radr.job.dto.Requests.*;
import com.radr.job.entity.CompanyWatch;
import com.radr.job.repository.CompanyWatchRepository;
import com.radr.job.service.WatchService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/watchlist")
public class WatchController {


    private final WatchService service;
    private final CompanyWatchRepository watches;
    public WatchController(WatchService service,CompanyWatchRepository watches) { this.service=service;this.watches=watches; }
    @GetMapping List<CompanyWatch> list(Principal p) { return watches.findByOwnerIdOrderByCreatedAtDesc(Long.valueOf(p.getName())); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) CompanyWatch create(@Valid @RequestBody Create input,Principal p) {
        return service.create(Long.valueOf(p.getName()),input.careersUrl(),input.emailAlerts());
    }
    @PostMapping("/{id}/sync") CompanyWatch sync(@PathVariable Long id,Principal p) { return service.sync(id,Long.valueOf(p.getName()),false); }
    @PatchMapping("/{id}") CompanyWatch settings(@PathVariable Long id,@RequestBody Settings input,Principal p) { return service.settings(id,Long.valueOf(p.getName()),input.enabled(),input.emailAlerts()); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void delete(@PathVariable Long id,Principal p) { service.delete(id,Long.valueOf(p.getName())); }
}
