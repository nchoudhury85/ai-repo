package com.example.dashboardservice.service;

import com.example.dashboardservice.dto.AdminOverviewResponse;
import com.example.dashboardservice.dto.TimeSeriesPoint;
import com.example.dashboardservice.repository.TransactionRepository;
import com.example.dashboardservice.repository.UserProfileRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class AdminDashboardService {

    private final UserProfileRepository userProfileRepository;
    private final TransactionRepository transactionRepository;

    public AdminDashboardService(UserProfileRepository userProfileRepository,
                                  TransactionRepository transactionRepository) {
        this.userProfileRepository = userProfileRepository;
        this.transactionRepository = transactionRepository;
    }

    public AdminOverviewResponse getOverview() {
        Instant now = Instant.now();
        Instant weekStart = now.minus(7, ChronoUnit.DAYS);
        Instant monthStart = now.minus(30, ChronoUnit.DAYS);

        long totalUsers = userProfileRepository.count();

        var moneyThisWeek = transactionRepository.sumAmountBetween(weekStart, now);
        var moneyThisMonth = transactionRepository.sumAmountBetween(monthStart, now);

        // 12 weeks / 12 months of trend data — enough for a meaningful chart without
        // scanning the whole transactions table on every dashboard load.
        Instant twelveWeeksAgo = now.minus(84, ChronoUnit.DAYS);
        Instant twelveMonthsAgo = now.minus(365, ChronoUnit.DAYS);

        List<TimeSeriesPoint> weeklySeries = transactionRepository.weeklyTotalsAllUsers(twelveWeeksAgo, now)
                .stream()
                .map(row -> new TimeSeriesPoint(row.getPeriodStart(), row.getTotal()))
                .toList();

        List<TimeSeriesPoint> monthlySeries = transactionRepository.monthlyTotalsAllUsers(twelveMonthsAgo, now)
                .stream()
                .map(row -> new TimeSeriesPoint(row.getPeriodStart(), row.getTotal()))
                .toList();

        return new AdminOverviewResponse(totalUsers, moneyThisWeek, moneyThisMonth, weeklySeries, monthlySeries);
    }
}
