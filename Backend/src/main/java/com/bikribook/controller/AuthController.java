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
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {
    private final UserService service;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final JwtDecoder googleJwtDecoder;

    public AuthController(UserService s, UserRepository u, PasswordEncoder e, JwtService j, JwtDecoder googleJwtDecoder) {
        service = s;
        users = u;
        encoder = e;
        jwt = j;
        this.googleJwtDecoder = googleJwtDecoder;
    }

    @PostMapping("/google")
    public ResponseEntity<?> google(@RequestBody GoogleCredential r) {
        Jwt google = verifiedGoogleJwt(r == null ? null : r.credential());
        if (google == null) return ResponseEntity.status(401).body(Map.of("message", "Invalid Google credential"));
        User u = service.findOrCreateGoogleUser(google.getClaimAsString("name"), google.getClaimAsString("email"));
        return loginResponse(u);
    }

    @PostMapping("/google/set-password")
    public ResponseEntity<?> googleSetPassword(@RequestBody GoogleSetPassword r) {
        Jwt google = verifiedGoogleJwt(r == null ? null : r.credential());
        if (google == null) return ResponseEntity.status(401).body(Map.of("message", "Invalid Google credential"));
        if (r.password() == null || !r.password().equals(r.confirmPassword()))
            return ResponseEntity.badRequest().body(Map.of("message", "Passwords do not match"));
        try {
            service.setPasswordForEmail(google.getClaimAsString("email"), r.password());
            return ResponseEntity.ok(Map.of("message", "Password updated"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    private Jwt verifiedGoogleJwt(String credential) {
        if (credential == null || credential.isBlank()) return null;
        try {
            Jwt decoded = googleJwtDecoder.decode(credential);
            String issuer = decoded.getIssuer() == null ? "" : decoded.getIssuer().toString();
            Object verified = decoded.getClaims().get("email_verified");
            if (!(issuer.equals("https://accounts.google.com") || issuer.equals("accounts.google.com"))
                    || !Boolean.TRUE.equals(verified) || decoded.getClaimAsString("email") == null) return null;
            return decoded;
        } catch (JwtException e) { return null; }
    }

    private ResponseEntity<?> loginResponse(User u) {
        return ResponseEntity.ok(Map.of("token", jwt.generate(u.getEmail()), "user",
                Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail())));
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
    public record GoogleCredential(String credential) {}
    public record GoogleSetPassword(String credential, String password, String confirmPassword) {}
}
