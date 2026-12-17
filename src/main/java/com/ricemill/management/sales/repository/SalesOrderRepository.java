package com.ricemill.management.sales.repository;

import com.ricemill.management.sales.entity.SalesOrder;
import com.ricemill.management.sales.enums.PaymentStatus;
import com.ricemill.management.sales.enums.SalesOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long> {

    Optional<SalesOrder> findByOrderNumber(String orderNumber);

    List<SalesOrder> findByCustomerId(Long customerId);

    List<SalesOrder> findByOrderStatus(SalesOrderStatus orderStatus);

    List<SalesOrder> findByPaymentStatus(PaymentStatus paymentStatus);

    @Query("SELECT o FROM SalesOrder o WHERE o.orderDate >= :startDate AND o.orderDate <= :endDate AND o.active = true")
    List<SalesOrder> findByOrderDateRange(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    boolean existsByOrderNumber(String orderNumber);

    Optional<SalesOrder> findTopByOrderByIdDesc();

    Optional<SalesOrder> findTopByOrderNumberStartingWithOrderByOrderNumberDesc(String prefix);

    List<SalesOrder> findByActiveTrue();

    Optional<SalesOrder> findByIdAndActiveTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM SalesOrder o WHERE o.id = :id AND o.active = true")
    Optional<SalesOrder> findByIdAndActiveTrueForUpdate(@Param("id") Long id);

    @Query("SELECT o FROM SalesOrder o WHERE o.active = true AND (o.orderNumber LIKE %:keyword% OR o.notes LIKE %:keyword% OR CAST(o.id AS string) LIKE %:keyword%)")
    List<SalesOrder> searchByKeyword(@Param("keyword") String keyword);
}