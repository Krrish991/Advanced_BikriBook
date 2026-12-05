package com.bikribook.repository;
import com.bikribook.entity.SecurityAnswer; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface SecurityAnswerRepository extends JpaRepository<SecurityAnswer,Long>{List<SecurityAnswer> findAllByUserId(Long userId);}
