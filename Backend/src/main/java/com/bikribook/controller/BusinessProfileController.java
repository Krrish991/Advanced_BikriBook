package com.bikribook.controller;

import com.bikribook.entity.*;
import com.bikribook.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/business-profile")
public class BusinessProfileController {
    private final UserRepository users;
    private final BusinessProfileRepository profiles;

    public BusinessProfileController(UserRepository u, BusinessProfileRepository p) {
        users = u;
        profiles = p;
    }

    @GetMapping
    public ResponseEntity<Response> get(Authentication a) {
        return profiles.findByUserId(user(a).getId())
                .map(p -> ResponseEntity.ok(new Response(p.getBusinessName(), p.getOwnerName())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping
    public Response save(Authentication a, @Valid @RequestBody Request r) {
        User u = user(a);
        BusinessProfile p = profiles.findByUserId(u.getId()).orElseGet(BusinessProfile::new);
        p.setUser(u);
        p.setBusinessName(r.businessName());
        p.setOwnerName(r.ownerName());
        profiles.save(p);
        return new Response(p.getBusinessName(), p.getOwnerName());
    }

    private User user(Authentication a) {
        return users
                .findByEmail(a.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public record Request(@NotBlank String businessName, @NotBlank String ownerName) {}

    public record Response(String businessName, String ownerName) {}
}
