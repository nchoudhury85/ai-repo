package com.example.dashboardservice.service;

import com.example.dashboardservice.dto.TimeSeriesPoint;
import com.example.dashboardservice.dto.UserOverviewResponse;
import com.example.dashboardservice.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class UserDashboardService {

    private final TransactionRepository transactionRepository;

    public UserDashboardService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public UserOverviewResponse getOverview(String userId) {
        Instant now = Instant.now();
        Instant weekStart = now.minus(7, ChronoUnit.DAYS);
        Instant monthStart = now.minus(30, ChronoUnit.DAYS);

        var moneyThisWeek = transactionRepository.sumAmountForUserBetween(userId, weekStart, now);
        var moneyThisMonth = transactionRepository.sumAmountForUserBetween(userId, monthStart, now);

        Instant twelveWeeksAgo = now.minus(84, ChronoUnit.DAYS);
        Instant twelveMonthsAgo = now.minus(365, ChronoUnit.DAYS);

        List<TimeSeriesPoint> weeklySeries = transactionRepository.weeklyTotalsForUser(userId, twelveWeeksAgo, now)
                .stream()
                .map(row -> new TimeSeriesPoint(row.getPeriodStart(), row.getTotal()))
                .toList();

        List<TimeSeriesPoint> monthlySeries = transactionRepository.monthlyTotalsForUser(userId, twelveMonthsAgo, now)
                .stream()
                .map(row -> new TimeSeriesPoint(row.getPeriodStart(), row.getTotal()))
                .toList();

        return new UserOverviewResponse(moneyThisWeek, moneyThisMonth, weeklySeries, monthlySeries);
    }
}
