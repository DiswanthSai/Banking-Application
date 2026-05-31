package com.example.bank_system.controller;

import com.example.bank_system.dto.*;
import com.example.bank_system.service.AccountService;
import com.example.bank_system.service.ScheduledTaskService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AccountController {

    private final AccountService accountService;
    private final ScheduledTaskService scheduledTaskService;

    public AccountController(AccountService accountService,
            ScheduledTaskService scheduledTaskService) {
        this.accountService = accountService;
        this.scheduledTaskService = scheduledTaskService;
    }

    @PostMapping("/openAccount")
    public ResponseEntity<?> openAccount(@RequestBody OpenAccountRequest request) {
        try {
            OpenAccountResponse response = accountService.openAccount(request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "An error occurred while opening the account"));
        }
    }

    @DeleteMapping("/closeAccount/{accountNumber}")
    public ResponseEntity<?> closeAccount(@PathVariable Long accountNumber) {
        try {
            accountService.closeAccount(accountNumber);
            return ResponseEntity.ok(Map.of("status", "Account " + accountNumber + " closed successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "An error occurred while closing the account"));
        }
    }

    @PostMapping("/withdraw")
    public ResponseEntity<?> withdraw(@RequestBody WithdrawRequest request) {
        try {
            TransactionResponse response = accountService.withdraw(request);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "An error occurred during withdrawal"));
        }
    }

    @PostMapping("/deposit")
    public ResponseEntity<?> deposit(@RequestBody DepositRequest request) {
        try {
            TransactionResponse response = accountService.deposit(request);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "An error occurred during deposit"));
        }
    }

    @PostMapping("/transaction")
    public ResponseEntity<?> transfer(@RequestBody TransferRequest request) {
        try {
            TransactionResponse response = accountService.transfer(request);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "An error occurred during transfer"));
        }
    }

    @PostMapping("/getTransactionHistory")
    public ResponseEntity<?> getTransactionHistory(@RequestBody TransactionHistoryRequest request) {
        try {
            List<TransactionHistoryItem> history = accountService.getTransactionHistory(request);
            return ResponseEntity.ok(history);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "An error occurred fetching history"));
        }
    }

    @PostMapping("/getMonthlyStatement")
    public ResponseEntity<?> getMonthlyStatement(@RequestBody MonthlyStatementRequest request) {
        try {
            MonthlyStatementResponse response = scheduledTaskService.getMonthlyStatement(request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "An error occurred fetching the statement"));
        }
    }
}
