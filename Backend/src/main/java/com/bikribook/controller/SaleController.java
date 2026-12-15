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
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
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
        LocalDate businessToday = LocalDate.now(BUSINESS_ZONE);
        if (r.date() != null && !r.date().equals(businessToday))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sales can only be created for the current business date");
        if (r.items() == null || r.items().isEmpty())
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "At least one order item is required");
        Sale s = new Sale();
        s.setUser(user(a));
        s.setCreatedAt(LocalDateTime.now(BUSINESS_ZONE));
        s.setPaymentMode(r.paymentMode());
        populateSale(s, r);
        return response(sales.save(s));
    }

    @PutMapping("/{id}")
    @Transactional
    public Response update(Authentication a, @PathVariable Long id, @Valid @RequestBody Request r) {
        Sale sale = ownedSale(a, id);
        requireCurrentBusinessDate(sale);
        if (r.date() != null && !r.date().equals(sale.getCreatedAt().toLocalDate()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A sale's original business date cannot be changed");
        if (r.items() == null || r.items().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one order item is required");
        sale.getItems().clear();
        sale.setPaymentMode(r.paymentMode());
        populateSale(sale, r);
        return response(sales.save(sale));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication a, @PathVariable Long id) {
        Sale sale = ownedSale(a, id);
        requireCurrentBusinessDate(sale);
        sales.delete(sale);
    }

    private void populateSale(Sale sale, Request request) {
        if (request.items() == null || request.items().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one order item is required");
        BigDecimal total = BigDecimal.ZERO;
        for (ItemRequest item : request.items()) {
            if (item.quantity() < 1)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be positive");
            SaleItem saleItem = new SaleItem();
            saleItem.setItemName(item.itemName().trim());
            saleItem.setQuantity(item.quantity());
            saleItem.setRate(item.rate());
            saleItem.setSubtotal(item.rate().multiply(BigDecimal.valueOf(item.quantity())));
            total = total.add(saleItem.getSubtotal());
            sale.addItem(saleItem);
        }
        sale.setTotal(total);
    }

    private Sale ownedSale(Authentication authentication, Long id) {
        Long userId = user(authentication).getId();
        return sales.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));
    }

    private void requireCurrentBusinessDate(Sale sale) {
        LocalDate saleDate = sale.getCreatedAt().toLocalDate();
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (saleDate.isBefore(today))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Past sales are read-only");
        if (!saleDate.equals(today))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only current business date sales can be modified");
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
            @NotNull @Valid List<ItemRequest> items,
            LocalDate date) {}

    public record ItemRequest(
            @NotBlank String itemName,
            @Min(1) int quantity,
            @NotNull @DecimalMin("0.01") BigDecimal rate) {}

    public record Item(String itemName, int quantity, BigDecimal rate, BigDecimal subtotal) {}

    public record Response(
            Long id, LocalDateTime createdAt, BigDecimal total, PaymentMode paymentMode, List<Item> items) {}
}
