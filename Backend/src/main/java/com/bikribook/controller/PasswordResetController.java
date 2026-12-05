package com.bikribook.controller;

import com.bikribook.entity.PasswordResetToken;
import com.bikribook.entity.SecurityAnswer;
import com.bikribook.entity.User;
import com.bikribook.repository.PasswordResetTokenRepository;
import com.bikribook.repository.SecurityAnswerRepository;
import com.bikribook.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
    private static final Map<String, String> QUESTIONS = Map.of(
            "first_school", "What was the name of your first school?",
            "birth_city", "In which city were you born?",
            "mother_maiden_name", "What is your mother's maiden name?",
            "first_pet", "What was the name of your first pet?");
    private final UserRepository users;
    private final SecurityAnswerRepository answers;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder encoder;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public PasswordResetController(UserRepository users, SecurityAnswerRepository answers,
            PasswordResetTokenRepository resetTokens, PasswordEncoder encoder) {
        this.users = users;
        this.answers = answers;
        this.resetTokens = resetTokens;
        this.encoder = encoder;
    }

    @PostMapping("/request")
    public Map<String, Object> request(@Valid @RequestBody Request r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(email).orElse(null);
        SecurityAnswer answer = user == null ? null : answers.findAllByUserId(user.getId()).stream().findFirst().orElse(null);
        if (answer == null || !QUESTIONS.containsKey(answer.getQuestionKey()))
            return Map.of("available", false, "message", "If an account matches this email, recovery instructions are available.");
        return Map.of("available", true, "email", user.getEmail(), "questionKey", answer.getQuestionKey(), "question", QUESTIONS.get(answer.getQuestionKey()));
    }

    @PostMapping("/verify")
    @Transactional
    public Map<String, String> verify(@Valid @RequestBody Verify r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        Attempt attempt = attempts.computeIfAbsent(email, ignored -> new Attempt());
        synchronized (attempt) {
            if (attempt.lockedUntil > Instant.now().getEpochSecond())
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Unable to verify the supplied information. Try again later.");
            User user = users.findByEmail(email).orElse(null);
            SecurityAnswer stored = user == null ? null : answers.findAllByUserId(user.getId()).stream().findFirst().orElse(null);
            boolean valid = stored != null && r.answer() != null && !r.answer().isBlank()
                    && encoder.matches(normalize(r.answer()), stored.getAnswerHash());
            if (!valid) {
                attempt.count++;
                if (attempt.count >= 5) { attempt.lockedUntil = Instant.now().getEpochSecond() + 900; attempt.count = 0; }
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to verify the supplied information");
            }
            byte[] secretBytes = new byte[32];
            random.nextBytes(secretBytes);
            String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);
            String id = UUID.randomUUID().toString();
            PasswordResetToken token = new PasswordResetToken();
            token.setTokenId(id);
            token.setTokenHash(hash(secret));
            token.setUser(user);
            token.setExpiresAt(Instant.now().plusSeconds(600));
            token.setUsed(false);
            resetTokens.save(token);
            attempts.remove(email);
            return Map.of("resetToken", id + "." + secret);
        }
    }

    @PostMapping("/reset")
    @Transactional
    public Map<String, String> reset(@Valid @RequestBody Reset r) {
        if (!r.password().matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{8,}$"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 8 characters and include uppercase, lowercase, number, and special character");
        if (!r.password().equals(r.confirmPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        String[] parts = r.resetToken().split("\\.", 2);
        if (parts.length != 2) throw invalidToken();
        PasswordResetToken token = resetTokens.findByTokenIdForUpdate(parts[0]).orElseThrow(PasswordResetController::invalidToken);
        if (token.isUsed() || !token.getExpiresAt().isAfter(Instant.now()) || !MessageDigest.isEqual(token.getTokenHash().getBytes(StandardCharsets.UTF_8), hash(parts[1]).getBytes(StandardCharsets.UTF_8)))
            throw invalidToken();
        token.setUsed(true);
        token.getUser().setPassword(encoder.encode(r.password()));
        users.save(token.getUser());
        resetTokens.save(token);
        return Map.of("message", "Password updated");
    }

    @PostMapping("/security-answers")
    @Transactional
    public Map<String, String> set(Authentication auth, @Valid @RequestBody Setup r) {
        User u = users.findByEmail(auth.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        String question = r.answers().keySet().stream().findFirst().orElse("");
        String answer = r.answers().get(question);
        if (!QUESTIONS.containsKey(question) || answer == null || answer.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid security question and answer");
        answers.deleteAll(answers.findAllByUserId(u.getId()));
        SecurityAnswer saved = new SecurityAnswer();
        saved.setUser(u);
        saved.setQuestionKey(question);
        saved.setAnswerHash(encoder.encode(normalize(answer)));
        answers.save(saved);
        return Map.of("message", "Security answer saved");
    }

    private static String normalize(String answer) { return answer.trim().toLowerCase(Locale.ROOT); }
    private static String hash(String value) {
        try { return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static ResponseStatusException invalidToken() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset token is invalid or expired"); }

    private static class Attempt { int count; long lockedUntil; }
    public record Request(@NotBlank @Email String email) {}
    public record Verify(@NotBlank @Email String email, @NotBlank String answer) {}
    public record Setup(@jakarta.validation.constraints.NotEmpty Map<@NotBlank String, @NotBlank String> answers) {}
    public record Reset(@NotBlank String resetToken, @NotBlank String password, @NotBlank String confirmPassword) {}
}
