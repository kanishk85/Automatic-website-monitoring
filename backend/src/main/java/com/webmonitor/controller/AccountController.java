package com.webmonitor.controller;

import com.webmonitor.entity.MonitorAccount;
import com.webmonitor.repository.AccountRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Locale;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequestMapping("/api/auth")
public class AccountController {
    private final AccountRepository accounts;
    private final PasswordEncoder passwords;

    public AccountController(AccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    public AccountView register(@Valid @RequestBody Registration registration) {
        if (registration.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password is too long. Use at most 72 UTF-8 bytes.");
        }
        var account = new MonitorAccount();
        account.email = registration.email().strip().toLowerCase(Locale.ROOT);
        account.passwordHash = passwords.encode(registration.password());
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(CONFLICT, "An account already uses that email.");
        }
        return new AccountView(account.email);
    }

    @GetMapping("/me")
    public AccountView currentAccount(Principal principal) {
        return new AccountView(principal.getName());
    }

    public record Registration(@NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Size(min = 8, max = 72) String password) {}
    public record AccountView(String email) {}
}
