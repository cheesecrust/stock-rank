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
public class TradeRequestDto {
    private Integer userId;
    private Integer stockNo;
    private String type; // "BUY" or "SELL"
    private Integer volume;
    private Integer price;

    // 주문/트리거 옵션 (선택값)
    // orderType 미지정 시: price > 0이면 LIMIT, 아니면 MARKET 처리
    private String orderType; // MARKET or LIMIT
    private String conditionType; // NONE, STOP_LOSS, TAKE_PROFIT, TIME
    private Integer triggerPrice; // 조건부 가격(손절/익절)
    private LocalDateTime expireAt; // 유효 시간(예약 주문)
}
