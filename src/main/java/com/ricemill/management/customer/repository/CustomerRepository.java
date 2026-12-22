package com.ricemill.management.customer.repository;

import com.ricemill.management.customer.entity.Customer;
import com.ricemill.management.customer.enums.CustomerType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByCustomerCode(String customerCode);

    Optional<Customer> findTopByOrderByIdDesc();

    boolean existsByCustomerCode(String customerCode);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumberAndIdNot(String phoneNumber, Long id);

    boolean existsByGstNumber(String gstNumber);

    boolean existsByGstNumberAndIdNot(String gstNumber, Long id);

    List<Customer> findByCustomerNameContainingIgnoreCase(String customerName);

    Optional<Customer> findByIdAndActiveTrue(Long id);

    /**
     * Loads an active customer under a pessimistic write lock so concurrent sales orders
     * cannot both read the same outstanding balance and exceed the credit limit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = :id and c.active = true")
    Optional<Customer> findByIdAndActiveTrueForUpdate(@Param("id") Long id);

    List<Customer> findByActiveTrue();

    List<Customer> findByCustomerType(CustomerType customerType);

    List<Customer> findByCityIgnoreCase(String city);

    List<Customer> findByGstNumber(String gstNumber);

    Optional<Customer> findByPhoneNumber(String phoneNumber);
}