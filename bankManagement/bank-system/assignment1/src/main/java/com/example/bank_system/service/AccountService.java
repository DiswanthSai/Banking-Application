package com.example.bank_system.service;

import com.example.bank_system.dto.*;
import com.example.bank_system.entity.Account;
import com.example.bank_system.entity.Transaction;
import com.example.bank_system.entity.User;
import com.example.bank_system.enums.AccountType;
import com.example.bank_system.enums.StatusEnum;
import com.example.bank_system.enums.TransactionCategory;
import com.example.bank_system.enums.TransactionType;
import com.example.bank_system.repository.AccountRepository;
import com.example.bank_system.repository.TransactionRepository;
import com.example.bank_system.repository.UserRepository;
import com.example.bank_system.util.Constants;
import com.example.bank_system.util.PinUtil;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository,
            UserRepository userRepository,
            TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    // ─────────────────────────────────────────────
    // OPEN ACCOUNT
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    public OpenAccountResponse openAccount(OpenAccountRequest request) {
        // 1. Initial Deposit Validation (ONLY for SAVINGS)
        if (AccountType.SAVINGS.equals(request.getAccountType())) {
            if (request.getInitialDeposit() == null
                    || request.getInitialDeposit().compareTo(Constants.MIN_SAVINGS_INITIAL_DEPOSIT) < 0) {
                throw new IllegalArgumentException("For savings account minimum initial deposit should be $100");
            }
        }

        // 2. Identify or Create User
        User user = userRepository.findByEmail(request.getEmail())
                .orElseGet(() -> {
                    if (request.getName() == null || request.getName().isBlank()) {
                        throw new IllegalArgumentException("User name is required for new user creation");
                    }
                    User newUser = new User();
                    newUser.setName(request.getName());
                    newUser.setEmail(request.getEmail());
                    return userRepository.save(newUser);
                });

        // 3. Generate Unique Account Number
        String accountNumberStr = String.valueOf(System.currentTimeMillis()).substring(3, 13);
        Long accountNumber = Long.parseLong(accountNumberStr);
        while (accountRepository.existsById(accountNumber)) {
            accountNumberStr = String.valueOf(System.currentTimeMillis()).substring(3, 13);
            accountNumber = Long.parseLong(accountNumberStr);
        }

        // 4. Create Account
        Account account = new Account();
        account.setAccountNumber(accountNumber);
        account.setUser(user);
        account.setAccountType(request.getAccountType());
        account.setBalance(request.getInitialDeposit() != null ? request.getInitialDeposit() : BigDecimal.ZERO);
        account.setMonthlyTransactionCount(0);
        account.setMonthlyWithdrawalCount(0);
        account.setCreatedAt(LocalDateTime.now());
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);

        // 5. Initial deposit transaction record
        if (request.getInitialDeposit() != null && request.getInitialDeposit().compareTo(BigDecimal.ZERO) > 0) {
            Transaction tx = buildTx(account, TransactionType.DEPOSIT, TransactionCategory.NORMAL,
                    request.getInitialDeposit(), BigDecimal.ZERO, account.getBalance(), null);
            tx.setStatus(StatusEnum.SUCCESS);
            transactionRepository.save(tx);
        }

        OpenAccountResponse response = new OpenAccountResponse();
        response.setAccountNumber(accountNumber);
        response.setStatus("Account successfully opened");
        return response;
    }

    // ─────────────────────────────────────────────
    // CLOSE ACCOUNT
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    public void closeAccount(Long accountNumber) {
        Account account = accountRepository.findById(accountNumber)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + accountNumber));

        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException(
                    "Account cannot be closed. Balance must be zero before closing. Current balance: $"
                            + account.getBalance());
        }

        accountRepository.delete(account);
    }

    // ─────────────────────────────────────────────
    // WITHDRAW
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse withdraw(WithdrawRequest request) {
        Account account = accountRepository.findByIdForUpdate(request.getAccountNumber())
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        BigDecimal amount = request.getAmount();
        BigDecimal balanceBefore = account.getBalance();

        try {
            validatePositiveAmount(amount);

            if (account.getAccountType() == AccountType.SAVINGS) {
                if (account.getMonthlyWithdrawalCount() >= Constants.MAX_FREE_WITHDRAWALS) {
                    throw new RuntimeException("Withdrawal limit exceeded for savings account");
                }
                if (account.getBalance().subtract(amount).compareTo(Constants.MIN_SAVINGS_BALANCE) < 0) {
                    throw new RuntimeException("Minimum balance violation: savings accounts must maintain $"
                            + Constants.MIN_SAVINGS_BALANCE);
                }
                account.incrementWithdrawalCount();
            } else if (account.getAccountType() == AccountType.CHECKING) {
                handleCheckingTransaction(account);
            }

            if (account.getBalance().subtract(amount).compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("Insufficient funds");
            }

            account.setBalance(account.getBalance().subtract(amount));
            account.setUpdatedAt(LocalDateTime.now());
            accountRepository.save(account);

            Transaction tx = buildTx(account, TransactionType.WITHDRAWAL, TransactionCategory.NORMAL,
                    amount, balanceBefore, account.getBalance(), null);
            tx.setStatus(StatusEnum.SUCCESS);
            transactionRepository.save(tx);

            return new TransactionResponse("Withdrawal successful", "SUCCESS", account.getBalance());

        } catch (Exception e) {
            logFailedTransaction(account, TransactionType.WITHDRAWAL, amount, balanceBefore, e.getMessage());
            throw e;
        }
    }

    // ─────────────────────────────────────────────
    // DEPOSIT
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse deposit(DepositRequest request) {
        Account account = accountRepository.findByIdForUpdate(request.getAccountNumber())
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        BigDecimal amount = request.getAmount();
        BigDecimal balanceBefore = account.getBalance();

        try {
            validatePositiveAmount(amount);

            // Fix #1: ONLY Checking accounts get the fee rule on deposit
            if (account.getAccountType() == AccountType.CHECKING) {
                handleCheckingTransaction(account);
            }

            account.setBalance(account.getBalance().add(amount));
            account.setUpdatedAt(LocalDateTime.now());
            accountRepository.save(account);

            Transaction tx = buildTx(account, TransactionType.DEPOSIT, TransactionCategory.NORMAL,
                    amount, balanceBefore, account.getBalance(), null);
            tx.setStatus(StatusEnum.SUCCESS);
            transactionRepository.save(tx);

            return new TransactionResponse("Deposit successful", "SUCCESS", account.getBalance());

        } catch (Exception e) {
            logFailedTransaction(account, TransactionType.DEPOSIT, amount, balanceBefore, e.getMessage());
            throw e;
        }
    }

    // ─────────────────────────────────────────────
    // TRANSFER
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    public TransactionResponse transfer(TransferRequest request) {
        Long fromAccId = request.getFromAccount();
        Long toAccId = request.getToAccount();

        if (fromAccId.equals(toAccId)) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }
        if (!accountRepository.existsById(toAccId)) {
            throw new IllegalArgumentException("To Account number is invalid");
        }

        // Acquire locks in a consistent order to prevent deadlocks
        Long firstLock = fromAccId < toAccId ? fromAccId : toAccId;
        Long secondLock = fromAccId < toAccId ? toAccId : fromAccId;

        Account firstAccount = accountRepository.findByIdForUpdate(firstLock)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + firstLock));
        Account secondAccount = accountRepository.findByIdForUpdate(secondLock)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + secondLock));

        Account fromAccount = firstAccount.getAccountNumber().equals(fromAccId) ? firstAccount : secondAccount;
        Account toAccount = firstAccount.getAccountNumber().equals(toAccId) ? firstAccount : secondAccount;

        BigDecimal amount = request.getAmount();
        BigDecimal fromBalanceBefore = fromAccount.getBalance();
        BigDecimal toBalanceBefore = toAccount.getBalance();

        try {
            validatePositiveAmount(amount);

            // Fix #6: Apply savings withdrawal rules on the sender
            if (fromAccount.getAccountType() == AccountType.SAVINGS) {
                if (fromAccount.getMonthlyWithdrawalCount() >= Constants.MAX_FREE_WITHDRAWALS) {
                    throw new RuntimeException("Withdrawal limit exceeded for savings account");
                }
                if (fromAccount.getBalance().subtract(amount).compareTo(Constants.MIN_SAVINGS_BALANCE) < 0) {
                    throw new RuntimeException("Minimum balance violation: savings accounts must maintain $"
                            + Constants.MIN_SAVINGS_BALANCE);
                }
                fromAccount.incrementWithdrawalCount();
            } else if (fromAccount.getAccountType() == AccountType.CHECKING) {
                handleCheckingTransaction(fromAccount);
            }

            if (fromAccount.getBalance().subtract(amount).compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("Insufficient funds for transfer");
            }

            fromAccount.setBalance(fromAccount.getBalance().subtract(amount));
            toAccount.setBalance(toAccount.getBalance().add(amount));

            // Apply checking rules to the receiver too
            if (toAccount.getAccountType() == AccountType.CHECKING) {
                handleCheckingTransaction(toAccount);
            }

            // Post-fee guard: ensure from balance is still not negative after any fee
            if (fromAccount.getBalance().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("Insufficient funds after transfer fees");
            }

            fromAccount.setUpdatedAt(LocalDateTime.now());
            toAccount.setUpdatedAt(LocalDateTime.now());
            accountRepository.save(fromAccount);
            accountRepository.save(toAccount);

            Transaction fromTx = buildTx(fromAccount, TransactionType.TRANSFER, TransactionCategory.NORMAL,
                    amount, fromBalanceBefore, fromAccount.getBalance(), toAccount.getAccountNumber());
            fromTx.setStatus(StatusEnum.SUCCESS);
            transactionRepository.save(fromTx);

            Transaction toTx = buildTx(toAccount, TransactionType.TRANSFER, TransactionCategory.NORMAL,
                    amount, toBalanceBefore, toAccount.getBalance(), fromAccount.getAccountNumber());
            toTx.setStatus(StatusEnum.SUCCESS);
            transactionRepository.save(toTx);

            return new TransactionResponse("Transfer successful", "SUCCESS", fromAccount.getBalance());

        } catch (Exception e) {
            logFailedTransaction(fromAccount, TransactionType.TRANSFER, amount, fromBalanceBefore, e.getMessage());
            throw e;
        }
    }

    // ─────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────

    /** Fix #5: Single place for checking fee logic. */
    private void handleCheckingTransaction(Account account) {
        if (account.getAccountType() == AccountType.CHECKING) {
            account.incrementTransactionCount();
            if (account.getMonthlyTransactionCount() > Constants.MAX_FREE_TRANSACTIONS) {
                chargeFee(account, Constants.CHECKING_FEE);
            }
        }
    }

    /** Fix #2: Verify balance BEFORE deducting fee to prevent going negative. */
    private void chargeFee(Account account, BigDecimal feeAmount) {
        if (account.getBalance().compareTo(feeAmount) < 0) {
            throw new RuntimeException("Insufficient funds for transaction fee");
        }
        BigDecimal balanceBefore = account.getBalance();
        account.setBalance(account.getBalance().subtract(feeAmount));
        account.setUpdatedAt(LocalDateTime.now());

        Transaction feeTx = buildTx(account, TransactionType.WITHDRAWAL, TransactionCategory.FEE,
                feeAmount, balanceBefore, account.getBalance(), null);
        feeTx.setStatus(StatusEnum.SUCCESS);
        transactionRepository.save(feeTx);
    }

    /** Fix #3: Log FAILED transactions so audit trail is always complete. */
    private void logFailedTransaction(Account account, TransactionType type,
            BigDecimal amount, BigDecimal balanceBefore, String reason) {
        try {
            Transaction tx = buildTx(account, type, TransactionCategory.NORMAL,
                    amount, balanceBefore, balanceBefore, null);
            tx.setStatus(StatusEnum.FAILED);
            tx.setFailureReason(reason);
            transactionRepository.save(tx);
        } catch (Exception ignored) {
            // Best-effort: don't mask the original exception
        }
    }

    /** Fix #8: No timestamp needed — @PrePersist on Transaction handles it. */
    private Transaction buildTx(Account account, TransactionType type, TransactionCategory category,
            BigDecimal amount, BigDecimal balanceBefore, BigDecimal balanceAfter,
            Long referenceAccountNumber) {
        Transaction tx = new Transaction();
        tx.setAccount(account);
        tx.setTransactionType(type);
        tx.setCategory(category);
        tx.setAmount(amount);
        tx.setBalanceBefore(balanceBefore);
        tx.setBalanceAfter(balanceAfter);
        tx.setReferenceAccountNumber(referenceAccountNumber);
        return tx;
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    // ─────────────────────────────────────────────
    // TRANSACTION HISTORY
    // ─────────────────────────────────────────────
    public List<TransactionHistoryItem> getTransactionHistory(TransactionHistoryRequest request) {
        if (!accountRepository.existsById(request.getAccountNumber())) {
            throw new IllegalArgumentException("Account not found: " + request.getAccountNumber());
        }

        LocalDateTime start = request.getStartDate() != null
                ? request.getStartDate().atStartOfDay()
                : LocalDate.of(2000, 1, 1).atStartOfDay();

        LocalDateTime end = request.getEndDate() != null
                ? request.getEndDate().atTime(23, 59, 59)
                : LocalDateTime.now();

        List<Transaction> transactions = transactionRepository
                .findByAccountAndDateRange(request.getAccountNumber(), start, end);

        return transactions.stream().map(tx -> {
            TransactionHistoryItem item = new TransactionHistoryItem();
            item.setTransactionId(tx.getTransactionId());
            item.setTransactionType(tx.getTransactionType());
            item.setCategory(tx.getCategory());
            item.setAmount(tx.getAmount());
            item.setBalanceBefore(tx.getBalanceBefore());
            item.setBalanceAfter(tx.getBalanceAfter());
            item.setStatus(tx.getStatus());
            item.setFailureReason(tx.getFailureReason());
            item.setTimestamp(tx.getTimestamp());
            item.setReferenceAccountNumber(tx.getReferenceAccountNumber());
            return item;
        }).collect(Collectors.toList());
    }
}
