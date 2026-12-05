package com.bikribook.controller;

import com.bikribook.entity.*;
import com.bikribook.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/password-reset")
public class PasswordResetController {
    private final UserRepository users;
    private final SecurityAnswerRepository answers;
    private final PasswordEncoder encoder;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public PasswordResetController(UserRepository u, SecurityAnswerRepository a, PasswordEncoder e) {
        users = u;
        answers = a;
        encoder = e;
    }

    @PostMapping("/request")
    public Map<String, String> request(@RequestBody Request r) {
        return Map.of(
                "message", "If an account matches this email, follow the security-question reset process.");
    }

    @PostMapping("/security-answers")
    @Transactional
    public Map<String, String> set(Authentication auth, @Valid @RequestBody Setup r) {
        User u =
                users
                        .findByEmail(auth.getName())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        answers.deleteAll(answers.findAllByUserId(u.getId()));
        for (var e : r.answers().entrySet()) {
            SecurityAnswer a = new SecurityAnswer();
            a.setUser(u);
            a.setQuestionKey(e.getKey());
            a.setAnswerHash(encoder.encode(e.getValue().trim().toLowerCase(Locale.ROOT)));
            answers.save(a);
        }
        return Map.of("message", "Security answers saved");
    }

    @PostMapping("/reset")
    @Transactional
    public Map<String, String> reset(@Valid @RequestBody Reset r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        Attempt st = attempts.computeIfAbsent(email, k -> new Attempt());
        synchronized (st) {
            if (st.lockedUntil > Instant.now().getEpochSecond())
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again later");
            User u = users.findByEmail(email).orElse(null);
            List<SecurityAnswer> stored = u == null ? List.of() : answers.findAllByUserId(u.getId());
            boolean valid =
                    u != null
                            && !stored.isEmpty()
                            && r.answers() != null
                            && stored.size() == r.answers().size()
                            && stored.stream()
                                    .allMatch(
                                            a ->
                                                    r.answers().containsKey(a.getQuestionKey())
                                                            && encoder.matches(
                                                                    r.answers()
                                                                            .get(a.getQuestionKey())
                                                                            .trim()
                                                                            .toLowerCase(Locale.ROOT),
                                                                    a.getAnswerHash()));
            if (!valid) {
                st.count++;
                if (st.count >= 5) {
                    st.lockedUntil = Instant.now().getEpochSecond() + 900;
                    st.count = 0;
                }
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unable to reset password with the supplied information");
            }
            u.setPassword(encoder.encode(r.password()));
            users.save(u);
            attempts.remove(email);
            return Map.of("message", "Password updated");
        }
    }

    private static class Attempt {
        int count;
        long lockedUntil;
    }

    public record Request(@Email String email) {}

    public record Setup(@NotEmpty Map<@NotBlank String, @NotBlank String> answers) {}

    public record Reset(
            @NotBlank @Email String email,
            @NotEmpty Map<@NotBlank String, @NotBlank String> answers,
            @NotBlank @Size(min = 8) String password) {}
}
