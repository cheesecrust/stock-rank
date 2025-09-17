package com.stock.survive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeHistoryDto {
    private String companyName;
    private String ticker;
    private String type;
    private Integer price;
    private Integer volume;
    private Integer totalAmount;
    private LocalDateTime createdAt;
    private String categoryName;
}

