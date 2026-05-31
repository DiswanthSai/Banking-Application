package com.example.bank_system.dto;

import java.math.BigDecimal;

public class TransactionResponse {
    private String message;
    private String status;
    private BigDecimal newBalance;

    public TransactionResponse() {}

    public TransactionResponse(String message, String status, BigDecimal newBalance) {
        this.message = message;
        this.status = status;
        this.newBalance = newBalance;
    }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getNewBalance() { return newBalance; }
    public void setNewBalance(BigDecimal newBalance) { this.newBalance = newBalance; }
}
