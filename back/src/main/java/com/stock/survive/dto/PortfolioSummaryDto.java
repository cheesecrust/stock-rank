package com.stock.survive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PortfolioSummaryDto {
    private Integer totalCash;
    private Integer totalStockValue;
    private Integer totalAsset;
    private Double totalReturnRate;
    private Integer realizedProfit;
    private Integer unrealizedProfit;
    private Integer totalInvested;
}

