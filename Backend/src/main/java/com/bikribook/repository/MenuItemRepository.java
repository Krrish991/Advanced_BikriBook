package com.bikribook.repository;

import com.bikribook.entity.MenuItem;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findAllByUserIdOrderByIdDesc(Long userId);

    Optional<MenuItem> findByIdAndUserId(Long id, Long userId);
}
