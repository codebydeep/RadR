package com.radr.fetcher.controller;
import com.radr.fetcher.service.FeedReader;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;

@RestController
public class FeedController {
    record Input(@NotBlank @Size(max=512) String careersUrl) {}
    private final FeedReader reader;
    public FeedController(FeedReader reader) { this.reader=reader; }
    @PostMapping("/internal/snapshot") FeedReader.Snapshot snapshot(@Valid @RequestBody Input input) {return reader.fetch(input.careersUrl());}
    @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<?> invalid(IllegalArgumentException e) {return ResponseEntity.badRequest().body(java.util.Map.of("error",e.getMessage()));}
    @ExceptionHandler(IllegalStateException.class) ResponseEntity<?> unavailable(IllegalStateException e) {return ResponseEntity.status(502).body(java.util.Map.of("error",e.getMessage()));}
}
