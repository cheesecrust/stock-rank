package com.stock.survive.controller;

import com.stock.survive.dto.ChartDataDto;
import com.stock.survive.dto.PortfolioSummaryDto;
import com.stock.survive.dto.PositionDto;
import com.stock.survive.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/portfolio")
public class PortfolioController {

    private final PortfolioService portfolioService;

    @GetMapping("/summary")
    public ResponseEntity<PortfolioSummaryDto> getPortfolioSummary(Authentication auth) {
        Integer userId = extractUserId(auth);
        PortfolioSummaryDto summary = portfolioService.getPortfolioSummary(userId);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/positions")
    public ResponseEntity<List<PositionDto>> getPositions(Authentication auth) {
        Integer userId = extractUserId(auth);
        List<PositionDto> positions = portfolioService.getPositions(userId);
        return ResponseEntity.ok(positions);
    }

    @GetMapping("/chart/asset-curve")
    public ResponseEntity<ChartDataDto> getAssetCurveChart(
            Authentication auth,
            @RequestParam(defaultValue = "30") int days) {
        Integer userId = extractUserId(auth);
        ChartDataDto chartData = portfolioService.getAssetCurveChart(userId, days);
        return ResponseEntity.ok(chartData);
    }

    @GetMapping("/chart/return-rate")
    public ResponseEntity<ChartDataDto> getReturnRateChart(
            Authentication auth,
            @RequestParam(defaultValue = "30") int days) {
        Integer userId = extractUserId(auth);
        ChartDataDto chartData = portfolioService.getReturnRateChart(userId, days);
        return ResponseEntity.ok(chartData);
    }

    @GetMapping("/chart/stock-returns")
    public ResponseEntity<ChartDataDto> getStockReturnComparison(Authentication auth) {
        Integer userId = extractUserId(auth);
        ChartDataDto chartData = portfolioService.getStockReturnComparison(userId);
        return ResponseEntity.ok(chartData);
    }

    @GetMapping("/chart/weights")
    public ResponseEntity<ChartDataDto> getPortfolioWeightChart(Authentication auth) {
        Integer userId = extractUserId(auth);
        ChartDataDto chartData = portfolioService.getPortfolioWeightChart(userId);
        return ResponseEntity.ok(chartData);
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
