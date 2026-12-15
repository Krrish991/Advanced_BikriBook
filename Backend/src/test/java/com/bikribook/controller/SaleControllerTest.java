package com.bikribook.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.bikribook.entity.PaymentMode;
import com.bikribook.entity.Sale;
import com.bikribook.entity.User;
import com.bikribook.repository.SaleRepository;
import com.bikribook.repository.UserRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class SaleControllerTest {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private final UserRepository users = org.mockito.Mockito.mock(UserRepository.class);
    private final SaleRepository sales = org.mockito.Mockito.mock(SaleRepository.class);
    private final SaleController controller = new SaleController(users, sales);
    private final Authentication auth = new UsernamePasswordAuthenticationToken("owner@example.com", "n/a");
    private final User owner = new User();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(owner, "id", 7L);
        when(users.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
    }

    @Test
    void historicalUpdateIsRejectedBeforeChangingTheSale() {
        Sale historical = saleOn(LocalDate.now(BUSINESS_ZONE).minusDays(1));
        when(sales.findByIdAndUserId(11L, 7L)).thenReturn(Optional.of(historical));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.update(auth, 11L, request(LocalDate.now(BUSINESS_ZONE), PaymentMode.ONLINE)));

        assertEquals(403, error.getStatusCode().value());
        assertEquals(LocalDate.now(BUSINESS_ZONE).minusDays(1), historical.getCreatedAt().toLocalDate());
        verify(sales, never()).save(historical);
    }

    @Test
    void historicalDeleteIsRejectedWithoutDeletingTheRecord() {
        Sale historical = saleOn(LocalDate.now(BUSINESS_ZONE).minusDays(1));
        when(sales.findByIdAndUserId(11L, 7L)).thenReturn(Optional.of(historical));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.delete(auth, 11L));

        assertEquals(403, error.getStatusCode().value());
        verify(sales, never()).delete(historical);
    }

    @Test
    void createRejectsAClientSubmittedHistoricalDate() {
        LocalDate yesterday = LocalDate.now(BUSINESS_ZONE).minusDays(1);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.create(auth, request(yesterday, PaymentMode.CASH)));
        assertEquals(403, error.getStatusCode().value());
        verify(sales, never()).save(org.mockito.ArgumentMatchers.any(Sale.class));
    }

    @Test
    void createRejectsZeroQuantityWithoutSaving() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.create(auth, requestWithQuantity(LocalDate.now(BUSINESS_ZONE), 0)));

        assertEquals(400, error.getStatusCode().value());
        verify(sales, never()).save(org.mockito.ArgumentMatchers.any(Sale.class));
    }

    @Test
    void createRejectsNegativeQuantityWithoutSaving() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.create(auth, requestWithQuantity(LocalDate.now(BUSINESS_ZONE), -1)));

        assertEquals(400, error.getStatusCode().value());
        verify(sales, never()).save(org.mockito.ArgumentMatchers.any(Sale.class));
    }

    @Test
    void todaysCreateUsesTheBusinessDateAndComputesTotals() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        when(sales.save(any(Sale.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SaleController.Response created = controller.create(auth, request(today, PaymentMode.CASH));

        assertEquals(today, created.createdAt().toLocalDate());
        assertEquals(PaymentMode.CASH, created.paymentMode());
        assertEquals(new java.math.BigDecimal("20.00"), created.total());
    }

    @Test
    void todaysUpdateCanChangeItemsAndPaymentButPreservesItsBusinessDate() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        Sale sale = saleOn(today);
        when(sales.findByIdAndUserId(11L, 7L)).thenReturn(Optional.of(sale));
        when(sales.save(any(Sale.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SaleController.Response updated = controller.update(auth, 11L, request(today, PaymentMode.ONLINE));

        assertEquals(today, updated.createdAt().toLocalDate());
        assertEquals(PaymentMode.ONLINE, updated.paymentMode());
        assertEquals(new java.math.BigDecimal("20.00"), updated.total());
        verify(sales).save(sale);
    }

    private Sale saleOn(LocalDate date) {
        Sale sale = new Sale();
        sale.setUser(owner);
        sale.setCreatedAt(date.atTime(12, 0));
        ReflectionTestUtils.setField(sale, "id", 11L);
        return sale;
    }

    private SaleController.Request request(LocalDate date, PaymentMode mode) {
        return requestWithQuantity(date, 2, mode);
    }

    private SaleController.Request requestWithQuantity(LocalDate date, int quantity) {
        return requestWithQuantity(date, quantity, PaymentMode.CASH);
    }

    private SaleController.Request requestWithQuantity(LocalDate date, int quantity, PaymentMode mode) {
        return new SaleController.Request(mode,
                List.of(new SaleController.ItemRequest("Tea", quantity, new java.math.BigDecimal("10.00"))), date);
    }
}
