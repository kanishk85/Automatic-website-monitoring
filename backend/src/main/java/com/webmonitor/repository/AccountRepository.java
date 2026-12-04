package com.webmonitor.repository;

import com.webmonitor.entity.MonitorAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<MonitorAccount, Long> {
    Optional<MonitorAccount> findByEmail(String email);
}
