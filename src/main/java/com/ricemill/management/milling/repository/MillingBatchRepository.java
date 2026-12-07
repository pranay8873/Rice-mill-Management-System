package com.ricemill.management.milling.repository;

import com.ricemill.management.milling.entity.MillingBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MillingBatchRepository extends JpaRepository<MillingBatch, Long> {

    Optional<MillingBatch> findByIdAndActiveTrue(Long id);

    Optional<MillingBatch> findByBatchCode(String batchCode);

    List<MillingBatch> findByActiveTrue();

    List<MillingBatch> findByFarmerIdAndActiveTrue(Long farmerId);

    List<MillingBatch> findByProcurementIdAndActiveTrue(Long procurementId);

    List<MillingBatch> findByMillingDateBetweenAndActiveTrue(LocalDate startDate, LocalDate endDate);

    List<MillingBatch> findByFarmerFullNameContainingIgnoreCaseAndActiveTrue(String farmerName);

    /** Used to build the next sequential business code for a given year prefix. */
    Optional<MillingBatch> findTopByBatchCodeStartingWithOrderByBatchCodeDesc(String prefix);

    long countByFarmerIdAndActiveTrue(Long farmerId);

    /** Total paddy already processed against one procurement; used to enforce the weight limit. */
    @Query("""
            select coalesce(sum(m.inputPaddyWeight), 0)
            from MillingBatch m
            where m.procurement.id = :procurementId and m.active = true
            """)
    BigDecimal sumInputPaddyWeightByProcurementId(@Param("procurementId") Long procurementId);

    @Query("""
            select coalesce(sum(m.inputPaddyWeight), 0)
            from MillingBatch m
            where m.farmer.id = :farmerId and m.active = true
            """)
    BigDecimal sumInputPaddyWeightByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(m.totalOutputWeight), 0)
            from MillingBatch m
            where m.farmer.id = :farmerId and m.active = true
            """)
    BigDecimal sumTotalOutputWeightByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(m.totalMillingCharge), 0)
            from MillingBatch m
            where m.farmer.id = :farmerId and m.active = true
            """)
    BigDecimal sumTotalMillingChargeByFarmerId(@Param("farmerId") Long farmerId);

    @Query("""
            select coalesce(sum(m.paidAmount), 0)
            from MillingBatch m
            where m.farmer.id = :farmerId and m.active = true
            """)
    BigDecimal sumPaidAmountByFarmerId(@Param("farmerId") Long farmerId);
}
