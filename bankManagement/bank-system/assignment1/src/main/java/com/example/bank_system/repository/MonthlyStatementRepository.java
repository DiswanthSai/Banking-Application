package com.example.bank_system.repository;

import com.example.bank_system.entity.MonthlyStatement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MonthlyStatementRepository extends JpaRepository<MonthlyStatement, Long> {

    @Query("SELECT ms FROM MonthlyStatement ms WHERE ms.account.accountNumber = :accountNumber AND ms.month = :month")
    Optional<MonthlyStatement> findByAccountNumberAndMonth(
            @Param("accountNumber") Long accountNumber,
            @Param("month") String month
    );
}
