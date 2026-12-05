package com.bikribook.controller;

import com.bikribook.entity.*;
import com.bikribook.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/menu-items")
public class MenuItemController {
    private final UserRepository users;
    private final MenuItemRepository items;

    public MenuItemController(UserRepository u, MenuItemRepository i) {
        users = u;
        items = i;
    }

    @GetMapping
    public List<Response> list(Authentication a) {
        return items.findAllByUserIdOrderByIdDesc(uid(a)).stream().map(this::response).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Response add(Authentication a, @Valid @RequestBody Request r) {
        MenuItem i = new MenuItem();
        i.setUser(user(a));
        return response(save(i, r));
    }

    @PutMapping("/{id}")
    public Response update(Authentication a, @PathVariable Long id, @Valid @RequestBody Request r) {
        MenuItem i =
                items
                        .findByIdAndUserId(id, uid(a))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return response(save(i, r));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication a, @PathVariable Long id) {
        MenuItem i =
                items
                        .findByIdAndUserId(id, uid(a))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        items.delete(i);
    }

    private MenuItem save(MenuItem i, Request r) {
        i.setName(r.name().trim());
        i.setPrice(r.price());
        i.setDescription(r.description());
        i.setActive(r.active() == null || r.active());
        return items.save(i);
    }

    private Response response(MenuItem i) {
        return new Response(i.getId(), i.getName(), i.getPrice(), i.getDescription(), i.isActive());
    }

    private Long uid(Authentication a) {
        return user(a).getId();
    }

    private User user(Authentication a) {
        return users
                .findByEmail(a.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public record Request(
            @NotBlank String name,
            @NotNull @DecimalMin("0.01") BigDecimal price,
            String description,
            Boolean active) {}

    public record Response(
            Long id, String name, BigDecimal price, String description, boolean active) {}
}
