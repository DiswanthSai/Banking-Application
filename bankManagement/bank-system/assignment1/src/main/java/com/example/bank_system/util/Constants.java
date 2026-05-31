package com.example.bank_system.util;

import java.math.BigDecimal;

public class Constants {
    public static final BigDecimal MIN_SAVINGS_INITIAL_DEPOSIT = new BigDecimal("100.00");
    public static final BigDecimal MIN_SAVINGS_BALANCE = new BigDecimal("100.00");
    public static final int MAX_FREE_WITHDRAWALS = 5;
    public static final int MAX_FREE_TRANSACTIONS = 10;
    public static final BigDecimal CHECKING_FEE = new BigDecimal("2.50");
    public static final BigDecimal SAVINGS_INTEREST_RATE = new BigDecimal("0.02"); // 2% monthly
    public static final BigDecimal PENALTY_FEE = new BigDecimal("5.00");
}
