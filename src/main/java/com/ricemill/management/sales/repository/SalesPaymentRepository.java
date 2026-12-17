package com.ricemill.management.sales.repository;

import com.ricemill.management.sales.entity.SalesPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SalesPaymentRepository extends JpaRepository<SalesPayment, Long> {
}