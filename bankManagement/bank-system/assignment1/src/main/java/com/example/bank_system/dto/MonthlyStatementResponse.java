package com.example.bank_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MonthlyStatementResponse {
    private Long accountNumber;
    private String month;
    private BigDecimal openingBalance;
    private BigDecimal closingBalance;
    private String transactionsJson;
    private LocalDateTime generatedAt;

    public Long getAccountNumber() { return accountNumber; }
    public void setAccountNumber(Long accountNumber) { this.accountNumber = accountNumber; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getClosingBalance() { return closingBalance; }
    public void setClosingBalance(BigDecimal closingBalance) { this.closingBalance = closingBalance; }
    public String getTransactionsJson() { return transactionsJson; }
    public void setTransactionsJson(String transactionsJson) { this.transactionsJson = transactionsJson; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }
}
