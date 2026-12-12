package com.radr.job.repository;
import com.radr.job.entity.Job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.time.Instant;
import java.util.*;
public interface JobRepository extends JpaRepository<Job, Long> {
    Optional<Job> findFirstByOwnerIdAndApplyUrl(Long ownerId, String applyUrl);
    Optional<Job> findByIdAndOwnerId(Long id, Long ownerId);
    Page<Job> findByOwnerId(Long ownerId, Pageable page);
    List<Job> findByOwnerId(Long ownerId);
    List<Job> findTop100ByStatusAndReminderSentAtIsNullAndDeadlineBetweenOrderByDeadlineAsc(Job.Status status, Instant start, Instant end);
}
