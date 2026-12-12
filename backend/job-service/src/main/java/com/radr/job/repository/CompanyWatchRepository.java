package com.radr.job.repository;
import com.radr.job.entity.CompanyWatch;


import java.time.Instant;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface CompanyWatchRepository extends JpaRepository<CompanyWatch,Long> {
    List<CompanyWatch> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);
    boolean existsByOwnerIdAndCareersUrl(Long ownerId,String careersUrl);
    long countByOwnerId(Long ownerId);
    List<CompanyWatch> findTop100ByEnabledTrueAndNextCheckAtLessThanEqualOrderByNextCheckAtAsc(Instant now);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from CompanyWatch w where w.id = :id")
    Optional<CompanyWatch> lockById(Long id);
}
