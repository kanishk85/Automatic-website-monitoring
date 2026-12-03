package com.webmonitor.repository;

import com.webmonitor.entity.MonitorAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<MonitorAccount, Long> {
    Optional<MonitorAccount> findByEmail(String email);

    @Query(value = "SELECT * FROM monitor_account WHERE email = :email FOR UPDATE", nativeQuery = true)
    Optional<MonitorAccount> lockByEmail(String email);
}
