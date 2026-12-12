package com.radr.notification.repository;
import com.radr.notification.entity.EmailDelivery;

import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
public interface EmailRepository extends JpaRepository<EmailDelivery,String> {
    List<EmailDelivery> findTop100ByDeliveredAtIsNullAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(Instant now);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EmailDelivery e where e.id = :id")
    Optional<EmailDelivery> lockById(String id);
}
