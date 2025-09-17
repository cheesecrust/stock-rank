package com.stock.survive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PositionDto {
    private String companyName;
    private String ticker;
    private Integer stockCnt;
    private BigDecimal unitPrice;
    private Integer currentPrice;
    private Integer evaluationProfit;
    private Double returnRate;
    private Integer totalValue;
    private String categoryName;
}

