package com.example.bank_system.entity;

import com.example.bank_system.enums.AccountType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Entity
@Table(name = "accounts", indexes = {
        @Index(name = "idx_user_id", columnList = "user_id")
})
public class Account {
    @Id
    private Long accountNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountType accountType;

    private BigDecimal balance = BigDecimal.ZERO;

    private Integer monthlyTransactionCount = 0;
    private Integer monthlyWithdrawalCount = 0;

    @Column(name = "cumulative_balance")
    private BigDecimal cumulativeBalance = BigDecimal.ZERO;

    @Column(name = "days_counted")
    private Integer daysCounted = 0;

    // Idempotency: track which month was last processed by cron
    @Column(name = "last_processed_month")
    private String lastProcessedMonth; // stored as "YYYY-MM"

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public void incrementTransactionCount() {
        this.monthlyTransactionCount++;
    }

    public void incrementWithdrawalCount() {
        this.monthlyWithdrawalCount++;
    }

    public Long getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(Long accountNumber) {
        this.accountNumber = accountNumber;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public void setAccountType(AccountType accountType) {
        this.accountType = accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public Integer getMonthlyTransactionCount() {
        return monthlyTransactionCount;
    }

    public void setMonthlyTransactionCount(Integer monthlyTransactionCount) {
        this.monthlyTransactionCount = monthlyTransactionCount;
    }

    public Integer getMonthlyWithdrawalCount() {
        return monthlyWithdrawalCount;
    }

    public void setMonthlyWithdrawalCount(Integer monthlyWithdrawalCount) {
        this.monthlyWithdrawalCount = monthlyWithdrawalCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @OneToMany(mappedBy = "account")
    private List<Transaction> transactions;

    public List<Transaction> getTransactions() {
        return transactions;
    }

    public void setTransactions(List<Transaction> transactions) {
        this.transactions = transactions;
    }

    public BigDecimal getCumulativeBalance() {
        return cumulativeBalance != null ? cumulativeBalance : BigDecimal.ZERO;
    }

    public void setCumulativeBalance(BigDecimal cumulativeBalance) {
        this.cumulativeBalance = cumulativeBalance;
    }

    public Integer getDaysCounted() {
        return daysCounted != null ? daysCounted : 0;
    }

    public void setDaysCounted(Integer daysCounted) {
        this.daysCounted = daysCounted;
    }

    public String getLastProcessedMonth() {
        return lastProcessedMonth;
    }

    public void setLastProcessedMonth(String lastProcessedMonth) {
        this.lastProcessedMonth = lastProcessedMonth;
    }
}
