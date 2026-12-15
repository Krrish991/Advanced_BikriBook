package com.bikribook.repository;

import com.bikribook.entity.Sale;
import com.bikribook.entity.PaymentMode;
import com.bikribook.dto.SalesPaymentSummary;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    Optional<Sale> findByIdAndUserId(Long id, Long userId);
    List<Sale> findAllByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Long userId, LocalDateTime start, LocalDateTime end);

    @Query("""
            SELECT new com.bikribook.dto.SalesPaymentSummary(
                COALESCE(SUM(CASE WHEN s.paymentMode = :cash THEN s.total ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN s.paymentMode = :online THEN s.total ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN s.paymentMode IN (:cash, :online) THEN s.total ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN s.paymentMode IS NULL THEN s.total ELSE 0 END), 0))
            FROM Sale s
            WHERE s.user.id = :userId AND s.createdAt >= :start AND s.createdAt < :end
            """)
    SalesPaymentSummary summarizePaymentModes(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("cash") PaymentMode cash,
            @Param("online") PaymentMode online);
}
