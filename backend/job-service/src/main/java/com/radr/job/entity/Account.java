package com.radr.job.entity;


import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "accounts")
public class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(unique = true, nullable = false) public String email;
    @JsonIgnore @Column(nullable = false) public String passwordHash;
    public String degree = "";
    public Integer batch;
    @Column(length = 2000) public String skills = "";
    public String preferredLocation = "";
    public boolean emailReminders = true;
}
