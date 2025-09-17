package com.stock.survive.service;

import com.stock.survive.dto.TradeHistoryDto;
import com.stock.survive.dto.TradeRequestDto;

import java.util.List;

public interface TradeService {
    
    void executeTrade(TradeRequestDto request);
    
    List<TradeHistoryDto> getTradeHistory(Integer userId);
    
    List<TradeHistoryDto> getTradeHistoryByStock(Integer userId, Integer stockNo);
    
    void updatePortfolio(Integer userId, Integer stockNo, String type, Integer volume, Integer price);
}
