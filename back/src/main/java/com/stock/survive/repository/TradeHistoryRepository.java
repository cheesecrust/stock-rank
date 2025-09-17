package com.stock.survive.repository;

import com.stock.survive.entity.TradeHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TradeHistoryRepository extends JpaRepository<TradeHistory, Long> {
    
    List<TradeHistory> findByUserNoOrderByCreatedAtDesc(Integer userNo);
    
    List<TradeHistory> findByUserNoAndStockNoOrderByCreatedAtDesc(Integer userNo, Integer stockNo);
    
    List<TradeHistory> findByUserNoAndTypeOrderByCreatedAtDesc(Integer userNo, TradeHistory.TradeType type);
}
