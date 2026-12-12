package com.radr.notification.entity;



import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="email_deliveries",indexes=@Index(name="email_due",columnList="deliveredAt,nextAttemptAt"))
public class EmailDelivery {
    @Id @Column(length=64) public String id;
    @Column(nullable=false,length=254) public String recipient;
    @Column(nullable=false,length=500) public String subject;
    @Column(nullable=false,length=50000) public String body;
    public Instant createdAt=Instant.now();
    public Instant deliveredAt;
    public Instant nextAttemptAt=Instant.now();
    public int attempts;
    public String lastError;
}
