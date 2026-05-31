package com.example.bank_system.dto;

public class MonthlyStatementRequest {
    private Long accountNumber;
    private String month; // "YYYY-MM" e.g. "2026-03"

    public Long getAccountNumber() { return accountNumber; }
    public void setAccountNumber(Long accountNumber) { this.accountNumber = accountNumber; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
}
