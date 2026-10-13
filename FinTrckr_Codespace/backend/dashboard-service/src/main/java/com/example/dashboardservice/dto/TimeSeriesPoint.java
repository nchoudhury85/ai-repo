package com.example.dashboardservice.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TimeSeriesPoint(
        Instant periodStart,
        BigDecimal amount
) {
}
