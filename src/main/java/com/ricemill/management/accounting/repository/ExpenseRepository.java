package com.ricemill.management.accounting.repository;

import com.ricemill.management.accounting.entity.Expense;
import com.ricemill.management.accounting.enums.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByExpenseCategoryOrderByExpenseDateDesc(ExpenseCategory category);

    List<Expense> findByExpenseDateBetweenOrderByExpenseDateDesc(LocalDateTime startDate, LocalDateTime endDate);

    List<Expense> findByPostedFalseOrderByExpenseDateDesc();

    List<Expense> findByPostedTrueOrderByExpenseDateDesc();

    List<Expense> findAllByOrderByExpenseDateDesc();

    List<Expense> findByDescriptionContaining(String keyword);
}