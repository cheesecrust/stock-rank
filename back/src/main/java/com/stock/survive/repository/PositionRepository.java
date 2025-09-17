package com.stock.survive.repository;

import com.stock.survive.entity.Position;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PositionRepository extends JpaRepository<Position, Long> {
    
    List<Position> findByUserNo(Integer userNo);
    
    Optional<Position> findByUserNoAndStockNo(Integer userNo, Integer stockNo);
    
    boolean existsByUserNoAndStockNo(Integer userNo, Integer stockNo);
}
