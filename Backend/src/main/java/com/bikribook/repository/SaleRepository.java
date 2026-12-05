package com.bikribook.repository;
import com.bikribook.entity.Sale; import org.springframework.data.jpa.repository.JpaRepository; import java.time.LocalDateTime; import java.util.List;
public interface SaleRepository extends JpaRepository<Sale,Long> { List<Sale> findAllByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(Long userId,LocalDateTime start,LocalDateTime end); }
