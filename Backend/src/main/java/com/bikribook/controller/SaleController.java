package com.bikribook.controller;

import com.bikribook.entity.*;
import com.bikribook.repository.*;
import com.bikribook.dto.SalesPaymentSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sales")
public class SaleController {
    private final UserRepository users;
    private final SaleRepository sales;

    public SaleController(UserRepository u, SaleRepository s) {
        users = u;
        sales = s;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Response> list(
            Authentication a,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long uid = user(a).getId();
        return sales
                .findAllByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
                        uid, date.atStartOfDay(), date.plusDays(1).atStartOfDay().minusNanos(1))
                .stream()
                .map(this::response)
                .toList();
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public SalesPaymentSummary paymentSummary(
            Authentication a,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return sales.summarizePaymentModes(
                user(a).getId(), date.atStartOfDay(), date.plusDays(1).atStartOfDay(),
                PaymentMode.CASH, PaymentMode.ONLINE);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Response create(Authentication a, @Valid @RequestBody Request r) {
        if (r.items() == null || r.items().isEmpty())
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "At least one order item is required");
        Sale s = new Sale();
        s.setUser(user(a));
        s.setPaymentMode(r.paymentMode());
        BigDecimal total = BigDecimal.ZERO;
        for (ItemRequest i : r.items()) {
            if (i.quantity() < 1)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
            SaleItem si = new SaleItem();
            si.setItemName(i.itemName().trim());
            si.setQuantity(i.quantity());
            si.setRate(i.rate());
            si.setSubtotal(i.rate().multiply(BigDecimal.valueOf(i.quantity())));
            total = total.add(si.getSubtotal());
            s.addItem(si);
        }
        s.setTotal(total);
        return response(sales.save(s));
    }

    private User user(Authentication a) {
        return users
                .findByEmail(a.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private Response response(Sale s) {
        return new Response(
                s.getId(),
                s.getCreatedAt(),
                s.getTotal(),
                s.getPaymentMode(),
                s.getItems().stream()
                        .map(i -> new Item(i.getItemName(), i.getQuantity(), i.getRate(), i.getSubtotal()))
                        .toList());
    }

    public record Request(
            @NotNull PaymentMode paymentMode,
            @NotNull @Valid List<ItemRequest> items) {}

    public record ItemRequest(
            @NotBlank String itemName,
            @Min(1) int quantity,
            @NotNull @DecimalMin("0.01") BigDecimal rate) {}

    public record Item(String itemName, int quantity, BigDecimal rate, BigDecimal subtotal) {}

    public record Response(
            Long id, LocalDateTime createdAt, BigDecimal total, PaymentMode paymentMode, List<Item> items) {}
}
