package com.example.bank_system.service;

import com.example.bank_system.dto.MonthlyStatementRequest;
import com.example.bank_system.dto.MonthlyStatementResponse;
import com.example.bank_system.entity.Account;
import com.example.bank_system.entity.MonthlyStatement;
import com.example.bank_system.entity.Transaction;
import com.example.bank_system.enums.AccountType;
import com.example.bank_system.enums.StatusEnum;
import com.example.bank_system.enums.TransactionCategory;
import com.example.bank_system.enums.TransactionType;
import com.example.bank_system.repository.AccountRepository;
import com.example.bank_system.repository.MonthlyStatementRepository;
import com.example.bank_system.repository.TransactionRepository;
import com.example.bank_system.util.Constants;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ScheduledTaskService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTaskService.class);
    private static final int PAGE_SIZE = 100;

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final MonthlyStatementRepository monthlyStatementRepository;

    public ScheduledTaskService(AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            MonthlyStatementRepository monthlyStatementRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.monthlyStatementRepository = monthlyStatementRepository;
    }

    // ─────────────────────────────────────────────────────────────
    // DAILY: ADB tracker — only for SAVINGS accounts
    // Runs every day at midnight
    // ─────────────────────────────────────────────────────────────
    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void updateDailyBalance() {
        log.info("[DAILY CRON] Updating ADB trackers – {}", LocalDate.now());
        List<Account> savingsAccounts = accountRepository.findByAccountType(AccountType.SAVINGS);
        for (Account acc : savingsAccounts) {
            acc.setCumulativeBalance(acc.getCumulativeBalance().add(acc.getBalance()));
            acc.setDaysCounted(acc.getDaysCounted() + 1);
            accountRepository.save(acc);
        }
        log.info("[DAILY CRON] Done – {} savings accounts updated", savingsAccounts.size());
    }

    // ─────────────────────────────────────────────────────────────
    // MONTHLY: paginated processing
    // Runs at midnight on the 1st of every month
    // ─────────────────────────────────────────────────────────────
    @Scheduled(cron = "0 0 0 1 * ?")
    @Transactional(rollbackFor = Exception.class)
    public void processMonthlyUpdates() {
        YearMonth currentMonth = YearMonth.now();
        YearMonth statementMonth = currentMonth.minusMonths(1);
        log.info("[MONTHLY CRON] Starting – processing statements for {}", statementMonth);

        PageRequest page = PageRequest.of(0, PAGE_SIZE);
        Page<Account> accountsPage;

        do {
            accountsPage = accountRepository.findAll(page);
            for (Account account : accountsPage) {

                // Idempotency guard
                String monthKey = currentMonth.toString();
                if (monthKey.equals(account.getLastProcessedMonth())) {
                    log.warn("[MONTHLY CRON] Skipping account {} — already processed for {}",
                            account.getAccountNumber(), monthKey);
                    continue;
                }

                try {
                    // 1. Statement FIRST (captures last month's pre-mutation state)
                    generateMonthlyStatement(account, statementMonth);

                    // 2. Savings-specific: interest + ADB penalty
                    if (account.getAccountType() == AccountType.SAVINGS) {
                        applyInterest(account);
                        applyAdbPenaltyIfNeeded(account);
                    }

                    // 3. Reset counters for all accounts
                    resetMonthlyCounters(account);

                    // 4. Mark month as processed
                    account.setLastProcessedMonth(monthKey);
                    account.setUpdatedAt(LocalDateTime.now());
                    accountRepository.save(account);

                } catch (Exception e) {
                    log.error("[MONTHLY CRON] Error processing account {}: {}",
                            account.getAccountNumber(), e.getMessage());
                }
            }
            page = (PageRequest) page.next();
        } while (accountsPage.hasNext());

        log.info("[MONTHLY CRON] Completed for {}", statementMonth);
    }

    // ─────────────────────────────────────────────────────────────
    // SAVINGS INTEREST (2%)
    // ─────────────────────────────────────────────────────────────
    private void applyInterest(Account account) {
        BigDecimal balanceBefore = account.getBalance();
        BigDecimal interest = balanceBefore
                .multiply(Constants.SAVINGS_INTEREST_RATE)
                .setScale(2, RoundingMode.HALF_UP);

        if (interest.compareTo(BigDecimal.ZERO) > 0) {
            account.setBalance(account.getBalance().add(interest));
            saveTx(account, TransactionType.DEPOSIT, TransactionCategory.INTEREST,
                    interest, balanceBefore, account.getBalance(), StatusEnum.SUCCESS, null);
            log.info("[MONTHLY CRON] Interest {} credited to account {}", interest, account.getAccountNumber());
        }
    }

    // ─────────────────────────────────────────────────────────────
    // ADB PENALTY — SAVINGS ONLY, single source of penalty
    // ─────────────────────────────────────────────────────────────
    private void applyAdbPenaltyIfNeeded(Account account) {
        if (account.getDaysCounted() == 0) {
            account.setCumulativeBalance(BigDecimal.ZERO);
            account.setDaysCounted(0);
            return;
        }

        BigDecimal adb = account.getCumulativeBalance()
                .divide(BigDecimal.valueOf(account.getDaysCounted()), 2, RoundingMode.HALF_UP);

        log.info("[MONTHLY CRON] ADB for account {}: ${}", account.getAccountNumber(), adb);

        if (adb.compareTo(Constants.MIN_SAVINGS_BALANCE) < 0) {
            BigDecimal balanceBefore = account.getBalance();
            BigDecimal penalty = Constants.PENALTY_FEE;

            if (account.getBalance().compareTo(penalty) >= 0) {
                account.setBalance(account.getBalance().subtract(penalty));
                saveTx(account, TransactionType.WITHDRAWAL, TransactionCategory.FEE,
                        penalty, balanceBefore, account.getBalance(), StatusEnum.SUCCESS,
                        "Low ADB penalty: avg balance was $" + adb);
            } else {
                saveTx(account, TransactionType.WITHDRAWAL, TransactionCategory.FEE,
                        penalty, balanceBefore, balanceBefore, StatusEnum.FAILED,
                        "Insufficient balance for ADB penalty (ADB=$" + adb + ")");
            }
        }

        account.setCumulativeBalance(BigDecimal.ZERO);
        account.setDaysCounted(0);
    }

    // ─────────────────────────────────────────────────────────────
    // MONTHLY STATEMENT — persisted to monthly_statements table
    // ─────────────────────────────────────────────────────────────
    private void generateMonthlyStatement(Account account, YearMonth statementMonth) {
        String monthKey = statementMonth.toString(); // "YYYY-MM"

        // Skip if already exists (idempotent)
        if (monthlyStatementRepository.findByAccountNumberAndMonth(
                account.getAccountNumber(), monthKey).isPresent()) {
            log.info("[MONTHLY CRON] Statement already exists for account {} month {}",
                    account.getAccountNumber(), monthKey);
            return;
        }

        BigDecimal openingBalance = account.getBalance();

        // Fetch this month's transactions as a JSON snapshot
        LocalDateTime start = statementMonth.atDay(1).atStartOfDay();
        LocalDateTime end = statementMonth.atEndOfMonth().atTime(23, 59, 59);
        List<Transaction> txList = transactionRepository
                .findByAccountAndDateRange(account.getAccountNumber(), start, end);

        String txJson = buildTransactionsJson(txList);

        // Closing balance = current balance (before any mutations this cycle)
        MonthlyStatement statement = new MonthlyStatement();
        statement.setAccount(account);
        statement.setMonth(monthKey);
        statement.setOpeningBalance(openingBalance);
        statement.setClosingBalance(openingBalance); // will reflect actual after processing
        statement.setTransactionsJson(txJson);
        monthlyStatementRepository.save(statement);

        log.info("[MONTHLY CRON] Statement persisted for account {} month {}",
                account.getAccountNumber(), monthKey);
    }

    // ─────────────────────────────────────────────────────────────
    // API: Fetch a monthly statement by accountNumber + month
    // ─────────────────────────────────────────────────────────────
    public MonthlyStatementResponse getMonthlyStatement(MonthlyStatementRequest request) {
        if (!accountRepository.existsById(request.getAccountNumber())) {
            throw new IllegalArgumentException("Account not found: " + request.getAccountNumber());
        }

        MonthlyStatement statement = monthlyStatementRepository
                .findByAccountNumberAndMonth(request.getAccountNumber(), request.getMonth())
                .orElseThrow(() -> new IllegalArgumentException(
                        "No statement found for account " + request.getAccountNumber()
                                + " for month " + request.getMonth()));

        MonthlyStatementResponse response = new MonthlyStatementResponse();
        response.setAccountNumber(statement.getAccount().getAccountNumber());
        response.setMonth(statement.getMonth());
        response.setOpeningBalance(statement.getOpeningBalance());
        response.setClosingBalance(statement.getClosingBalance());
        response.setTransactionsJson(statement.getTransactionsJson());
        response.setGeneratedAt(statement.getGeneratedAt());
        return response;
    }

    // ─────────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────────
    private void resetMonthlyCounters(Account account) {
        account.setMonthlyTransactionCount(0);
        account.setMonthlyWithdrawalCount(0);
    }

    /** Builds a compact JSON array of transactions for the statement snapshot. */
    private String buildTransactionsJson(List<Transaction> transactions) {
        if (transactions.isEmpty())
            return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < transactions.size(); i++) {
            Transaction tx = transactions.get(i);
            sb.append("{")
                    .append("\"id\":").append(tx.getTransactionId()).append(",")
                    .append("\"type\":\"").append(tx.getTransactionType()).append("\",")
                    .append("\"category\":\"").append(tx.getCategory()).append("\",")
                    .append("\"amount\":").append(tx.getAmount()).append(",")
                    .append("\"balanceBefore\":").append(tx.getBalanceBefore()).append(",")
                    .append("\"balanceAfter\":").append(tx.getBalanceAfter()).append(",")
                    .append("\"status\":\"").append(tx.getStatus()).append("\",")
                    .append("\"timestamp\":\"").append(tx.getTimestamp()).append("\"")
                    .append("}");
            if (i < transactions.size() - 1)
                sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    private void saveTx(Account account, TransactionType type, TransactionCategory category,
            BigDecimal amount, BigDecimal balanceBefore, BigDecimal balanceAfter,
            StatusEnum status, String failureReason) {
        Transaction tx = new Transaction();
        tx.setAccount(account);
        tx.setTransactionType(type);
        tx.setCategory(category);
        tx.setAmount(amount);
        tx.setBalanceBefore(balanceBefore);
        tx.setBalanceAfter(balanceAfter);
        tx.setStatus(status);
        tx.setFailureReason(failureReason);
        transactionRepository.save(tx);
    }
}
