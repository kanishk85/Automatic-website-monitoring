package com.webmonitor.entity;

import jakarta.persistence.*;

@Entity
public class MonitorAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, unique = true, length = 254)
    public String email;

    @Column(nullable = false, length = 100)
    public String passwordHash;
}
