package com.radr.notification.controller;
import com.radr.notification.entity.EmailDelivery;
import com.radr.notification.repository.EmailRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Map;

@RestController
public class EmailController {
    record Request(@NotBlank @Pattern(regexp="[a-f0-9]{64}") String id,@NotBlank @Email @Size(max=254) String recipient,
        @NotBlank @Size(max=500) @Pattern(regexp="[^\\r\\n]+") String subject,@NotBlank @Size(max=50000) String body) {}
    private final EmailRepository repository;
    public EmailController(EmailRepository repository) {this.repository=repository;}
    @PostMapping("/internal/emails") ResponseEntity<?> enqueue(@Valid @RequestBody Request request) {
        var existing=repository.findById(request.id());
        if(existing.isPresent()) {
            var record=existing.get();
            if(!record.recipient.equals(request.recipient()) || !record.subject.equals(request.subject()) || !record.body.equals(request.body()))
                return ResponseEntity.status(409).body(Map.of("error","Idempotency key already used for another email"));
            return ResponseEntity.ok(Map.of("id",record.id,"status",record.deliveredAt==null?"QUEUED":"DELIVERED"));
        }
        var record=new EmailDelivery();record.id=request.id();record.recipient=request.recipient();record.subject=request.subject();record.body=request.body();
        repository.saveAndFlush(record);
        return ResponseEntity.accepted().body(Map.of("id",record.id,"status","QUEUED"));
    }
    @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<?> duplicate() { return ResponseEntity.status(409).body(Map.of("error","Concurrent enqueue; retry the same idempotency key")); }
}
