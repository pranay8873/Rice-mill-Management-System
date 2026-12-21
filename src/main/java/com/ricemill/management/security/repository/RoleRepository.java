package com.ricemill.management.security.repository;

import com.ricemill.management.security.entity.Role;
import com.ricemill.management.security.enums.RoleName;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);

    /**
     * Acquire a pessimistic write lock (SELECT ... FOR UPDATE) on the ADMIN
     * role row. Used by the bootstrap flow to serialize concurrent first-time
     * admin registration across JVM instances and across application restarts.
     * The lock is released when the enclosing transaction commits or rolls back.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Role r WHERE r.name = :name")
    Optional<Role> findByNameLocked(@Param("name") RoleName name);
}