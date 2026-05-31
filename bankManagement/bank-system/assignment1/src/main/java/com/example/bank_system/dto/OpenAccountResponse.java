package com.example.bank_system.dto;

public class OpenAccountResponse {
    private Long accountNumber;
    private String status;

    public Long getAccountNumber() { return accountNumber; }
    public void setAccountNumber(Long accountNumber) { this.accountNumber = accountNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
