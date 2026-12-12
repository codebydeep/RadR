package com.radr.job.entity;


import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "jobs", indexes = @Index(name = "job_owner_deadline", columnList = "ownerId,deadline"))
public class Job {
    public enum Status { SAVED, APPLIED, INTERVIEW, OFFER, REJECTED }
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @JsonIgnore @Column(nullable = false) public Long ownerId;
    @NotBlank @Size(max = 200) public String company;
    @NotBlank @Size(max = 200) public String role;
    @NotBlank @Size(max = 2000) @Pattern(regexp = "https://[^\\s]+", message = "must be an HTTPS URL") public String applyUrl;
    @Size(max = 200) public String location;
    @Size(max = 2000) public String requiredSkills;
    @Size(max = 500) public String eligibleDegrees;
    @Min(1950) @Max(2200) public Integer eligibleBatch;
    public Instant deadline;
    @JsonIgnore public Instant sourceDeadline;
    @Column(length=30000) @Size(max=30000) public String description;
    @Size(max=200) public String employmentType;
    @Size(max=200) public String department;
    public Instant publishedAt;
    public String sourceProvider;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Status status = Status.SAVED;
    @Column(length = 10000) @Size(max = 10000) public String notes;
    @JsonIgnore public Instant reminderSentAt;
    @Column(nullable = false) public Instant createdAt = Instant.now();
}
