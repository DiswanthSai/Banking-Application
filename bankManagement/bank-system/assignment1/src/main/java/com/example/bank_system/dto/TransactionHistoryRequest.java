package com.example.bank_system.dto;

import java.time.LocalDate;

public class TransactionHistoryRequest {
    private Long accountNumber;
    private LocalDate startDate;
    private LocalDate endDate;

    public Long getAccountNumber() { return accountNumber; }
    public void setAccountNumber(Long accountNumber) { this.accountNumber = accountNumber; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
