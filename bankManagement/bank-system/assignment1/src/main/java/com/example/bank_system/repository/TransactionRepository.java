package com.example.bank_system.repository;

import com.example.bank_system.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @Query("SELECT t FROM Transaction t WHERE t.account.accountNumber = :accountNumber " +
           "AND t.timestamp >= :startDate AND t.timestamp <= :endDate " +
           "ORDER BY t.timestamp DESC")
    List<Transaction> findByAccountAndDateRange(
            @Param("accountNumber") Long accountNumber,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );
}
