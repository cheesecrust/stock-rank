package com.stock.survive.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Table(name = "daily_scores")
public class DailyScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_key")
    private Long historyKey;

    @Column(name = "start_asset", nullable = false)
    private Long startAsset;

    @Column(name = "end_asset", nullable = false)
    private Long endAsset;

    @Column(name = "rate", nullable = false, precision = 8, scale = 1)
    private BigDecimal rate;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "user_no", nullable = false)
    private Integer userNo;

    @PrePersist
    void onCreate() {
        if (date == null) {
            date = LocalDate.now();
        }
    }
}
