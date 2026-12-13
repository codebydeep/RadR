package com.radr.job.controller;

import com.radr.job.dto.Requests.*;
import com.radr.job.entity.Account;
import com.radr.job.repository.AccountRepository;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import java.util.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AccountRepository accounts;
    private final PasswordEncoder encoder;

    public AuthController(AccountRepository accounts, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    Account signup(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        var email = input.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.findByEmail(email).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        var account = new Account();
        account.email = email;
        account.passwordHash = encoder.encode(input.password());
        accounts.saveAndFlush(account);
        loginSession(account, request);
        return account;
    }

    @PostMapping("/login")
    Account login(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        var account = accounts.findByEmail(input.email().trim().toLowerCase(Locale.ROOT))
                .filter(a -> encoder.matches(input.password(), a.passwordHash))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        loginSession(account, request);
        return account;
    }

    private void loginSession(Account account, HttpServletRequest request) {
        if (request.getSession(false) != null)
            request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(account.id.toString(), null, List.of()));
        SecurityContextHolder.setContext(context);
        request.getSession(true).setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);
    }
}
