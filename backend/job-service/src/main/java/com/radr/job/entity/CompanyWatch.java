package com.radr.job.entity;


import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Entity
@Table(name="company_watches", uniqueConstraints=@UniqueConstraint(columnNames={"ownerId","careersUrl"}))
public class CompanyWatch {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @JsonIgnore @Column(nullable=false) public Long ownerId;
    @Column(nullable=false, length=512) public String careersUrl;
    @Column(nullable=false) public String company;
    public String provider = "LEVER";
    public boolean enabled = true;
    public boolean emailAlerts = true;
    public boolean initialized;
    public Instant lastCheckedAt;
    public Instant nextCheckAt = Instant.now();
    public int totalSeen;
    public int lastNewCount;
    public String lastError;
    public Instant createdAt = Instant.now();
}
