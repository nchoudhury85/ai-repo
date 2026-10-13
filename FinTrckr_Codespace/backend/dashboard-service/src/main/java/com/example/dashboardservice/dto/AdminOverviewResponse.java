package com.example.dashboardservice.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminOverviewResponse(
        long totalUsers,
        BigDecimal moneyHandledThisWeek,
        BigDecimal moneyHandledThisMonth,
        List<TimeSeriesPoint> weeklySeries,   // last 12 weeks, all users combined
        List<TimeSeriesPoint> monthlySeries   // last 12 months, all users combined
) {
}
