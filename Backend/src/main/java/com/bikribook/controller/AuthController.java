package com.bikribook.controller;

import com.bikribook.dto.RegisterRequest;
import com.bikribook.entity.User;
import com.bikribook.repository.UserRepository;
import com.bikribook.security.JwtService;
import com.bikribook.service.UserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {
    private final UserService service;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserService s, UserRepository u, PasswordEncoder e, JwtService j) {
        service = s;
        users = u;
        encoder = e;
        jwt = j;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest r) {
        try {
            if (!r.getPassword().equals(r.getConfirmPassword()))
                return ResponseEntity.badRequest().body(Map.of("message", "Passwords do not match"));
            User u = service.registerUser(r.getName(), r.getEmail(), r.getPassword(), r.getSecurityQuestion(), r.getSecurityAnswer(), r.getBusinessName(), r.getOwnerName());
            return ResponseEntity.status(201)
                    .body(
                            Map.of(
                                    "message",
                                    "Registration successful",
                                    "id",
                                    u.getId(),
                                    "name",
                                    u.getName(),
                                    "email",
                                    u.getEmail()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginBody r) {
        User u =
                users.findByEmail(r.email() == null ? "" : r.email().trim().toLowerCase()).orElse(null);
        if (u == null || r.password() == null || !encoder.matches(r.password(), u.getPassword()))
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        return ResponseEntity.ok(
                Map.of(
                        "token",
                        jwt.generate(u.getEmail()),
                        "user",
                        Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail())));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }

    public record LoginBody(String email, String password) {}
}
