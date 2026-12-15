package com.bikribook.service;

import com.bikribook.entity.User;
import com.bikribook.entity.SecurityAnswer;
import com.bikribook.entity.BusinessProfile;
import com.bikribook.repository.BusinessProfileRepository;
import com.bikribook.repository.SecurityAnswerRepository;
import com.bikribook.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityAnswerRepository securityAnswers;
    private final BusinessProfileRepository businessProfiles;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, SecurityAnswerRepository securityAnswers, BusinessProfileRepository businessProfiles) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityAnswers = securityAnswers;
        this.businessProfiles = businessProfiles;
    }

    @Transactional
    public User registerUser(String name, String email, String password, String question, String answer, String businessName, String ownerName) {
        email = email.trim().toLowerCase(Locale.ROOT);
        if (businessName == null || businessName.isBlank()) throw new IllegalArgumentException("Business name is required");
        if (ownerName == null || ownerName.isBlank()) throw new IllegalArgumentException("Owner name is required");
        if (!java.util.Set.of("first_school", "birth_city", "mother_name", "first_pet").contains(question))
            throw new IllegalArgumentException("Choose a valid security question");
        if (answer == null || answer.trim().isEmpty()) throw new IllegalArgumentException("Security answer is required");
        if (!password.matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{8,}$"))
            throw new IllegalArgumentException("Password must be at least 8 characters and include uppercase, lowercase, number, and special character");
        if (userRepository.existsByEmail(email))
            throw new IllegalArgumentException("Email already registered");
        User user = new User();
        user.setName(name.trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));

        User saved = userRepository.save(user);
        SecurityAnswer securityAnswer = new SecurityAnswer();
        securityAnswer.setUser(saved);
        securityAnswer.setQuestionKey(question);
        securityAnswer.setAnswerHash(passwordEncoder.encode(answer.trim().toLowerCase(Locale.ROOT)));
        securityAnswers.save(securityAnswer);
        BusinessProfile profile = new BusinessProfile();
        profile.setUser(saved);
        profile.setBusinessName(businessName.trim());
        profile.setOwnerName(ownerName.trim());
        businessProfiles.save(profile);
        return saved;
    }

    @Transactional
    public User findOrCreateGoogleUser(String name, String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
            User user = new User();
            user.setName(name == null || name.isBlank() ? normalizedEmail : name.trim());
            user.setEmail(normalizedEmail);
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            User saved = userRepository.save(user);
            BusinessProfile profile = new BusinessProfile();
            profile.setUser(saved);
            profile.setBusinessName("My Business");
            profile.setOwnerName(saved.getName());
            businessProfiles.save(profile);
            return saved;
        });
    }

    @Transactional
    public void setPasswordForEmail(String email, String password) {
        if (password == null || !password.matches("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{8,}$"))
            throw new IllegalArgumentException("Password must be at least 8 characters and include uppercase, lowercase, number, and special character");
        User user = userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Google account is not registered"));
        user.setPassword(passwordEncoder.encode(password));
        userRepository.save(user);
    }
}
