package com.radr.job.entity;


import jakarta.persistence.*;

@Entity
@Table(name="watch_postings", uniqueConstraints=@UniqueConstraint(columnNames={"watchId","externalId"}))
public class WatchPosting {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public Long watchId;
    @Column(nullable=false) public String externalId;
    @Column(length=200) public String role;
    @Column(length=2000) public String applyUrl;
    public boolean alertPending;
}
