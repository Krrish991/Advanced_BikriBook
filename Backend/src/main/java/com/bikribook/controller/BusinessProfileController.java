package com.bikribook.controller;

import com.bikribook.entity.*;
import com.bikribook.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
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
    public Object get(Authentication a) {
        return profiles
                .findByUserId(user(a).getId())
                .<Object>map(
                        p ->
                                new Response(
                                        p.getBusinessName(), p.getOwnerName(), p.getPhoneNumber(), p.getAddress()))
                .orElse(null);
    }

    @PutMapping
    public Object save(Authentication a, @Valid @RequestBody Request r) {
        User u = user(a);
        BusinessProfile p = profiles.findByUserId(u.getId()).orElseGet(BusinessProfile::new);
        p.setUser(u);
        p.setBusinessName(r.businessName());
        p.setOwnerName(r.ownerName());
        p.setPhoneNumber(r.phoneNumber());
        p.setAddress(r.address());
        profiles.save(p);
        return new Response(p.getBusinessName(), p.getOwnerName(), p.getPhoneNumber(), p.getAddress());
    }

    private User user(Authentication a) {
        return users
                .findByEmail(a.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public record Request(
            @NotBlank String businessName,
            @NotBlank String ownerName,
            String phoneNumber,
            String address) {}

    public record Response(
            String businessName, String ownerName, String phoneNumber, String address) {}
}
