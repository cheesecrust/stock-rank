package com.stock.survive.repository;

import com.stock.survive.entity.AccountHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AccountHistoryRepository extends JpaRepository<AccountHistory, Long> {
    
    List<AccountHistory> findByUserNoOrderByCreatedAtDesc(Integer userNo);
    
    List<AccountHistory> findByUserNoAndTransactionValueGreaterThanOrderByCreatedAtDesc(Integer userNo, Integer transactionValue);
    
    List<AccountHistory> findByUserNoAndTransactionValueLessThanOrderByCreatedAtDesc(Integer userNo, Integer transactionValue);
}
