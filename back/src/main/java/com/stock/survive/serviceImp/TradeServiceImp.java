package com.stock.survive.serviceImp;

import com.stock.survive.dto.TradeHistoryDto;
import com.stock.survive.dto.TradeRequestDto;
import com.stock.survive.entity.*;
import com.stock.survive.repository.*;
import com.stock.survive.service.TradeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TradeServiceImp implements TradeService {

    private final TradeHistoryRepository tradeHistoryRepository;
    private final PositionRepository positionRepository;
    private final UserRepository userRepository;
    private final AccountHistoryRepository accountHistoryRepository;
    private final StockItemsRepository stockItemsRepository;
    private final StockRealtimeRepository stockRealtimeRepository;

    @Override
    @Transactional
    public void executeTrade(TradeRequestDto request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 실행 가격 결정 (시장가/지정가/조건부)
        int execPrice = resolveExecutionPrice(request);
        int totalAmount = execPrice * request.getVolume();

        if ("BUY".equals(request.getType())) {
            if (user.getCash() < totalAmount) {
                throw new RuntimeException("Insufficient cash");
            }
        } else if ("SELL".equals(request.getType())) {
            Optional<Position> position = positionRepository.findByUserNoAndStockNo(request.getUserId(), request.getStockNo());
            if (position.isEmpty() || position.get().getStockCnt() < request.getVolume()) {
                throw new RuntimeException("Insufficient stock");
            }
        }

        // 거래 실행
        updatePortfolio(request.getUserId(), request.getStockNo(), request.getType(), request.getVolume(), execPrice);

        // 거래 이력 기록
        TradeHistory tradeHistory = TradeHistory.builder()
                .userNo(request.getUserId())
                .stockNo(request.getStockNo())
                .type(TradeHistory.TradeType.valueOf(request.getType()))
                .price(execPrice)
                .volume(request.getVolume())
                .build();

        tradeHistoryRepository.save(tradeHistory);

        // 현금 잔고 업데이트
        int newCash = "BUY".equals(request.getType())
                ? user.getCash() - totalAmount
                : user.getCash() + totalAmount;

        user.setCash(newCash);
        userRepository.save(user);

        // 계좌 이력 기록
        AccountHistory accountHistory = AccountHistory.builder()
                .userNo(request.getUserId())
                .transactionValue("BUY".equals(request.getType()) ? -totalAmount : totalAmount)
                .remain((long) newCash)
                .build();

        accountHistoryRepository.save(accountHistory);
    }

    private int resolveExecutionPrice(TradeRequestDto request) {
        // 현재가 조회
        String ticker = stockItemsRepository.findById(Long.valueOf(request.getStockNo()))
                .map(StockItems::getTicker)
                .orElseThrow(() -> new RuntimeException("Stock not found"));

        int currentPrice = stockRealtimeRepository.findByTicker(ticker)
                .map(StockRealtime::getPrice)
                .orElseGet(() -> request.getPrice() != null ? request.getPrice() : 0);

        String orderType = request.getOrderType();
        if (orderType == null || orderType.isBlank()) {
            orderType = (request.getPrice() != null && request.getPrice() > 0) ? "LIMIT" : "MARKET";
        }
        String type = request.getType(); // BUY or SELL

        // 조건부(예약) 처리: 즉시 평가만 수행 (스케줄 보류)
        String condition = request.getConditionType();
        Integer trigger = request.getTriggerPrice();
        if (condition != null && !condition.isBlank() && trigger != null) {
            switch (condition) {
                case "STOP_LOSS":
                    if (!"SELL".equals(type) || currentPrice > trigger) {
                        throw new RuntimeException("조건 미충족(STOP_LOSS)");
                    }
                    break;
                case "TAKE_PROFIT":
                    if (!"SELL".equals(type) || currentPrice < trigger) {
                        throw new RuntimeException("조건 미충족(TAKE_PROFIT)");
                    }
                    break;
                case "TIME":
                    if (request.getExpireAt() == null) {
                        throw new RuntimeException("유효시간 미지정");
                    }
                    if (java.time.LocalDateTime.now().isBefore(request.getExpireAt())) {
                        throw new RuntimeException("예약주문 보류(스케줄 저장 미지원)");
                    }
                    break;
                default:
                    // NONE 또는 미지정은 무시
            }
        }

        if ("MARKET".equals(orderType)) {
            if (currentPrice <= 0) {
                throw new RuntimeException("시장가 가격 조회 실패");
            }
            return currentPrice;
        }

        // LIMIT
        Integer limitPrice = request.getPrice();
        if (limitPrice == null || limitPrice <= 0) {
            throw new RuntimeException("지정가 가격 미지정");
        }
        if ("BUY".equals(type)) {
            if (currentPrice <= limitPrice) return currentPrice;
            throw new RuntimeException("지정가 미체결(BUY)");
        } else {
            if (currentPrice >= limitPrice) return currentPrice;
            throw new RuntimeException("지정가 미체결(SELL)");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TradeHistoryDto> getTradeHistory(Integer userId) {
        List<TradeHistory> tradeHistories = tradeHistoryRepository.findByUserNoOrderByCreatedAtDesc(userId);
        List<TradeHistoryDto> tradeHistoryDtos = new ArrayList<>();

        for (TradeHistory tradeHistory : tradeHistories) {
            Optional<StockItems> stockItem = stockItemsRepository.findById(Long.valueOf(tradeHistory.getStockNo()));
            if (stockItem.isPresent()) {
                tradeHistoryDtos.add(TradeHistoryDto.builder()
                        .companyName(stockItem.get().getCompanyName())
                        .ticker(stockItem.get().getTicker())
                        .type(tradeHistory.getType().name())
                        .price(tradeHistory.getPrice())
                        .volume(tradeHistory.getVolume())
                        .totalAmount(tradeHistory.getPrice() * tradeHistory.getVolume())
                        .createdAt(tradeHistory.getCreatedAt())
                        .categoryName(stockItem.get().getCategory().getCategoryName())
                        .build());
            }
        }

        return tradeHistoryDtos;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TradeHistoryDto> getTradeHistoryByStock(Integer userId, Integer stockNo) {
        List<TradeHistory> tradeHistories = tradeHistoryRepository.findByUserNoAndStockNoOrderByCreatedAtDesc(userId, stockNo);
        List<TradeHistoryDto> tradeHistoryDtos = new ArrayList<>();

        for (TradeHistory tradeHistory : tradeHistories) {
            Optional<StockItems> stockItem = stockItemsRepository.findById(Long.valueOf(tradeHistory.getStockNo()));
            if (stockItem.isPresent()) {
                tradeHistoryDtos.add(TradeHistoryDto.builder()
                        .companyName(stockItem.get().getCompanyName())
                        .ticker(stockItem.get().getTicker())
                        .type(tradeHistory.getType().name())
                        .price(tradeHistory.getPrice())
                        .volume(tradeHistory.getVolume())
                        .totalAmount(tradeHistory.getPrice() * tradeHistory.getVolume())
                        .createdAt(tradeHistory.getCreatedAt())
                        .categoryName(stockItem.get().getCategory().getCategoryName())
                        .build());
            }
        }

        return tradeHistoryDtos;
    }

    @Override
    @Transactional
    public void updatePortfolio(Integer userId, Integer stockNo, String type, Integer volume, Integer price) {
        Optional<Position> existingPosition = positionRepository.findByUserNoAndStockNo(userId, stockNo);

        if ("BUY".equals(type)) {
            if (existingPosition.isPresent()) {
                Position position = existingPosition.get();
                int totalInvested = position.getUnitPrice().intValue() * position.getStockCnt() + price * volume;
                int newStockCnt = position.getStockCnt() + volume;
                BigDecimal newUnitPrice = BigDecimal.valueOf(totalInvested)
                        .divide(BigDecimal.valueOf(newStockCnt), 1, RoundingMode.HALF_UP);

                position.setStockCnt(newStockCnt);
                position.setUnitPrice(newUnitPrice);
                positionRepository.save(position);
            } else {
                Position newPosition = Position.builder()
                        .userNo(userId)
                        .stockNo(stockNo)
                        .unitPrice(BigDecimal.valueOf(price).setScale(1, RoundingMode.HALF_UP))
                        .stockCnt(volume)
                        .build();
                positionRepository.save(newPosition);
            }
        } else if ("SELL".equals(type)) {
            if (existingPosition.isPresent()) {
                Position position = existingPosition.get();
                int newStockCnt = position.getStockCnt() - volume;

                if (newStockCnt <= 0) {
                    positionRepository.delete(position);
                } else {
                    position.setStockCnt(newStockCnt);
                    positionRepository.save(position);
                }
            }
        }
    }
}

