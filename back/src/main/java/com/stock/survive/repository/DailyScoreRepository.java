package com.stock.survive.repository;

import com.stock.survive.entity.DailyScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailyScoreRepository extends JpaRepository<DailyScore, Long> {
    
    List<DailyScore> findByUserNoOrderByDateDesc(Integer userNo);
    
    Optional<DailyScore> findByUserNoAndDate(Integer userNo, LocalDate date);
    
    List<DailyScore> findByUserNoAndDateBetweenOrderByDateDesc(Integer userNo, LocalDate startDate, LocalDate endDate);
}
