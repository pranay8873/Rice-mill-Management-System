package com.ricemill.management.accounting.service;

import com.ricemill.management.accounting.entity.Expense;
import com.ricemill.management.accounting.enums.ExpenseCategory;
import com.ricemill.management.accounting.enums.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface ExpenseService {

    Expense createExpense(ExpenseCategory category, BigDecimal amount, PaymentMethod paymentMethod,
                          String description, String notes);

    List<Expense> getAllExpenses();

    Expense getExpenseById(Long id);

    Expense updateExpense(Long id, ExpenseCategory category, BigDecimal amount,
                          PaymentMethod paymentMethod, String description, String notes);

    void postExpense(Long id);
    BigDecimal getExpenseAmount(Long id);

    List<Expense> filterByCategory(ExpenseCategory category);

    List<Expense> filterByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    List<Expense> filterByPaymentMethod(PaymentMethod method);

    List<Expense> searchExpenses(String keyword);

    Boolean isExpensePosted(Long id);
}