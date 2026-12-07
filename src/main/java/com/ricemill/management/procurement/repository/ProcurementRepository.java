package com.ricemill.management.procurement.repository;

import com.ricemill.management.procurement.entity.Procurement;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProcurementRepository extends JpaRepository<Procurement, Long> {

    Optional<Procurement> findByIdAndActiveTrue(Long id);

    /**
     * Loads an active procurement while holding a row lock, so concurrent milling batches cannot
     * both observe the same remaining weight and over-process the same paddy.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Procurement p where p.id = :id and p.active = true")
    Optional<Procurement> findByIdAndActiveTrueForUpdate(@Param("id") Long id);

    Optional<Procurement> findByProcurementCode(String procurementCode);

    List<Procurement> findByActiveTrue();

    List<Procurement> findByFarmerIdAndActiveTrue(Long farmerId);

    List<Procurement> findByProcurementDateBetweenAndActiveTrue(LocalDate startDate, LocalDate endDate);

    List<Procurement> findByFarmerFullNameContainingIgnoreCaseAndActiveTrue(String farmerName);

    /** Used to build the next sequential business code for a given year prefix. */
    Optional<Procurement> findTopByProcurementCodeStartingWithOrderByProcurementCodeDesc(String prefix);

    long countByFarmerIdAndActiveTrue(Long farmerId);

    @Query("""
            select coalesce(sum(p.netWeight), 0)
            from Procurement p
            where p.farmer.id = :farmerId and p.active = true
            """)
    BigDecimal sumNetWeightByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(p.totalAmount), 0)
            from Procurement p
            where p.farmer.id = :farmerId and p.active = true
            """)
    BigDecimal sumTotalAmountByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(p.paidAmount), 0)
            from Procurement p
            where p.farmer.id = :farmerId and p.active = true
            """)
    BigDecimal sumPaidAmountByFarmerId(@Param("farmerId") Long farmerId);
}
