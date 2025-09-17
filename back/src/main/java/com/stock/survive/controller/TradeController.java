package com.stock.survive.controller;

import com.stock.survive.dto.TradeHistoryDto;
import com.stock.survive.dto.TradeRequestDto;
import com.stock.survive.service.TradeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trade")
public class TradeController {

    private final TradeService tradeService;

    @PostMapping("/execute")
    public ResponseEntity<String> executeTrade(
            Authentication auth,
            @RequestBody TradeRequestDto request) {
        Integer userId = extractUserId(auth);
        request.setUserId(userId);
        
        tradeService.executeTrade(request);
        return ResponseEntity.ok("Trade executed successfully");
    }

    @GetMapping("/history")
    public ResponseEntity<List<TradeHistoryDto>> getTradeHistory(Authentication auth) {
        Integer userId = extractUserId(auth);
        List<TradeHistoryDto> tradeHistory = tradeService.getTradeHistory(userId);
        return ResponseEntity.ok(tradeHistory);
    }

    @GetMapping("/history/{stockNo}")
    public ResponseEntity<List<TradeHistoryDto>> getTradeHistoryByStock(
            Authentication auth,
            @PathVariable Integer stockNo) {
        Integer userId = extractUserId(auth);
        List<TradeHistoryDto> tradeHistory = tradeService.getTradeHistoryByStock(userId, stockNo);
        return ResponseEntity.ok(tradeHistory);
    }

    private Integer extractUserId(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new RuntimeException("Unauthorized");
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof Integer) {
            return (Integer) principal;
        }
        if (principal instanceof Number) {
            return ((Number) principal).intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(principal));
        } catch (Exception e) {
            throw new RuntimeException("Invalid principal");
        }
    }
}
