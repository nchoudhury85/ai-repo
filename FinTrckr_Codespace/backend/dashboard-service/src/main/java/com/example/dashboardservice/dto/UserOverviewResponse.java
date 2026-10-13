package com.example.dashboardservice.dto;

import java.math.BigDecimal;
import java.util.List;

public record UserOverviewResponse(
        BigDecimal moneyHandledThisWeek,
        BigDecimal moneyHandledThisMonth,
        List<TimeSeriesPoint> weeklySeries,   // last 12 weeks, this user only
        List<TimeSeriesPoint> monthlySeries   // last 12 months, this user only
) {
}
