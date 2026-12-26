package com.ricemill.management.security.repository;

import com.ricemill.management.security.entity.FarmerOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface FarmerOtpRepository extends JpaRepository<FarmerOtp, Long> {

    Optional<FarmerOtp> findTopByPhoneNumberAndUsedAtIsNullAndInvalidatedAtIsNullOrderByCreatedAtDesc(
            String phoneNumber
    );

    Optional<FarmerOtp> findTopByPhoneNumberOrderByLastSentAtDesc(String phoneNumber);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE FarmerOtp o SET o.invalidatedAt = :now "
            + "WHERE o.phoneNumber = :phoneNumber AND o.usedAt IS NULL AND o.invalidatedAt IS NULL")
    int invalidateActiveOtpsForPhone(@Param("phoneNumber") String phoneNumber,
                                     @Param("now") LocalDateTime now);
}
