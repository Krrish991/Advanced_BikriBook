package com.bikribook.repository;

import com.bikribook.entity.SecurityAnswer;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecurityAnswerRepository extends JpaRepository<SecurityAnswer, Long> {
    List<SecurityAnswer> findAllByUserId(Long userId);
}
