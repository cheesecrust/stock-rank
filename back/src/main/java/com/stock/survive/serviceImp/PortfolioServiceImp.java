package com.stock.survive.serviceImp;

import com.stock.survive.dto.ChartDataDto;
import com.stock.survive.dto.PortfolioSummaryDto;
import com.stock.survive.dto.PositionDto;
import com.stock.survive.entity.DailyScore;
import com.stock.survive.entity.Position;
import com.stock.survive.entity.StockItems;
import com.stock.survive.entity.StockRealtime;
import com.stock.survive.entity.User;
import com.stock.survive.repository.DailyScoreRepository;
import com.stock.survive.repository.PositionRepository;
import com.stock.survive.repository.StockItemsRepository;
import com.stock.survive.repository.StockRealtimeRepository;
import com.stock.survive.repository.UserRepository;
import com.stock.survive.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PortfolioServiceImp implements PortfolioService {

    private final UserRepository userRepository;
    private final PositionRepository positionRepository;
    private final StockItemsRepository stockItemsRepository;
    private final StockRealtimeRepository stockRealtimeRepository;
    private final DailyScoreRepository dailyScoreRepository;

    @Override
    @Transactional(readOnly = true)
    public PortfolioSummaryDto getPortfolioSummary(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<Position> positions = positionRepository.findByUserNo(userId);

        int totalStockValue = 0;
        int totalInvested = 0;

        for (Position position : positions) {
            Optional<StockRealtime> stockRealtime = stockRealtimeRepository.findByTicker(
                    stockItemsRepository.findById(Long.valueOf(position.getStockNo()))
                            .map(StockItems::getTicker)
                            .orElse("")
            );

            if (stockRealtime.isPresent()) {
                int currentPrice = stockRealtime.get().getPrice();
                int stockValue = currentPrice * position.getStockCnt();
                int invested = position.getUnitPrice().intValue() * position.getStockCnt();

                totalStockValue += stockValue;
                totalInvested += invested;
            }
        }

        int totalAsset = user.getCash() + totalStockValue;
        int unrealizedProfit = totalStockValue - totalInvested;
        double totalReturnRate = totalInvested > 0 ? (double) unrealizedProfit / totalInvested * 100 : 0.0;

        return PortfolioSummaryDto.builder()
                .totalCash(user.getCash())
                .totalStockValue(totalStockValue)
                .totalAsset(totalAsset)
                .totalReturnRate(totalReturnRate)
                .realizedProfit(0)
                .unrealizedProfit(unrealizedProfit)
                .totalInvested(totalInvested)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PositionDto> getPositions(Integer userId) {
        List<Position> positions = positionRepository.findByUserNo(userId);
        List<PositionDto> positionDtos = new ArrayList<>();

        for (Position position : positions) {
            Optional<StockItems> stockItem = stockItemsRepository.findById(Long.valueOf(position.getStockNo()));
            if (stockItem.isPresent()) {
                Optional<StockRealtime> stockRealtime = stockRealtimeRepository.findByTicker(stockItem.get().getTicker());

                if (stockRealtime.isPresent()) {
                    int currentPrice = stockRealtime.get().getPrice();
                    int totalValue = currentPrice * position.getStockCnt();
                    int invested = position.getUnitPrice().intValue() * position.getStockCnt();
                    int evaluationProfit = totalValue - invested;
                    double returnRate = invested > 0 ? (double) evaluationProfit / invested * 100 : 0.0;

                    positionDtos.add(PositionDto.builder()
                            .companyName(stockItem.get().getCompanyName())
                            .ticker(stockItem.get().getTicker())
                            .stockCnt(position.getStockCnt())
                            .unitPrice(position.getUnitPrice())
                            .currentPrice(currentPrice)
                            .evaluationProfit(evaluationProfit)
                            .returnRate(returnRate)
                            .totalValue(totalValue)
                            .categoryName(stockItem.get().getCategory().getCategoryName())
                            .build());
                }
            }
        }

        return positionDtos;
    }

    @Override
    @Transactional(readOnly = true)
    public ChartDataDto getAssetCurveChart(Integer userId, int days) {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(days - 1L);

        List<DailyScore> scoresDesc = dailyScoreRepository
                .findByUserNoAndDateBetweenOrderByDateDesc(userId, start, end);
        List<DailyScore> scores = new ArrayList<>(scoresDesc);
        Collections.reverse(scores); // 오름차순으로 변환

        List<String> labels = new ArrayList<>();
        List<Long> assetData = new ArrayList<>();
        List<Double> rateData = new ArrayList<>();

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        int idx = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            labels.add(d.format(fmt));
            if (idx < scores.size() && scores.get(idx).getDate().equals(d)) {
                assetData.add(scores.get(idx).getEndAsset());
                rateData.add(scores.get(idx).getRate().doubleValue());
                idx++;
            } else {
                assetData.add(assetData.isEmpty() ? 0L : assetData.get(assetData.size() - 1));
                rateData.add(rateData.isEmpty() ? 0.0 : rateData.get(rateData.size() - 1));
            }
        }

        return ChartDataDto.builder()
                .labels(labels)
                .assetData(assetData)
                .returnRateData(rateData)
                .startDate(start)
                .endDate(end)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ChartDataDto getReturnRateChart(Integer userId, int days) {
        ChartDataDto base = getAssetCurveChart(userId, days);
        return ChartDataDto.builder()
                .labels(base.getLabels())
                .assetData(base.getAssetData())
                .returnRateData(base.getReturnRateData())
                .startDate(base.getStartDate())
                .endDate(base.getEndDate())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ChartDataDto getStockReturnComparison(Integer userId) {
        List<Position> positions = positionRepository.findByUserNo(userId);
        List<String> labels = new ArrayList<>();
        List<Double> returnRates = new ArrayList<>();

        for (Position position : positions) {
            Optional<StockItems> stockItem = stockItemsRepository.findById(Long.valueOf(position.getStockNo()));
            if (stockItem.isEmpty()) continue;
            Optional<StockRealtime> rt = stockRealtimeRepository.findByTicker(stockItem.get().getTicker());
            if (rt.isEmpty()) continue;

            int currentPrice = rt.get().getPrice();
            int invested = position.getUnitPrice().intValue() * position.getStockCnt();
            int totalValue = currentPrice * position.getStockCnt();
            int evalProfit = totalValue - invested;
            double rate = invested > 0 ? (double) evalProfit / invested * 100 : 0.0;

            labels.add(stockItem.get().getTicker());
            returnRates.add(rate);
        }

        return ChartDataDto.builder()
                .labels(labels)
                .assetData(new ArrayList<>())
                .returnRateData(returnRates)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ChartDataDto getPortfolioWeightChart(Integer userId) {
        List<Position> positions = positionRepository.findByUserNo(userId);
        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();

        for (Position position : positions) {
            Optional<StockItems> stockItem = stockItemsRepository.findById(Long.valueOf(position.getStockNo()));
            if (stockItem.isEmpty()) continue;
            Optional<StockRealtime> rt = stockRealtimeRepository.findByTicker(stockItem.get().getTicker());
            if (rt.isEmpty()) continue;

            int currentPrice = rt.get().getPrice();
            long totalValue = (long) currentPrice * position.getStockCnt();
            labels.add(stockItem.get().getTicker());
            values.add(totalValue);
        }

        return ChartDataDto.builder()
                .labels(labels)
                .assetData(values)
                .returnRateData(new ArrayList<>())
                .build();
    }
}
