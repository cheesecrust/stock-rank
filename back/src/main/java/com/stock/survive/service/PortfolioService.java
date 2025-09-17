package com.stock.survive.service;

import com.stock.survive.dto.ChartDataDto;
import com.stock.survive.dto.PortfolioSummaryDto;
import com.stock.survive.dto.PositionDto;

import java.util.List;

public interface PortfolioService {
    
    PortfolioSummaryDto getPortfolioSummary(Integer userId);
    
    List<PositionDto> getPositions(Integer userId);
    
    ChartDataDto getAssetCurveChart(Integer userId, int days);
    
    ChartDataDto getReturnRateChart(Integer userId, int days);

    // 종목별 수익률 비교 (라벨: 티커, returnRateData: 수익률)
    ChartDataDto getStockReturnComparison(Integer userId);

    // 포트폴리오 비중 차트 (라벨: 티커, assetData: 평가 금액)
    ChartDataDto getPortfolioWeightChart(Integer userId);
}
