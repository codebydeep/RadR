package com.radr.job.repository;
import com.radr.job.entity.WatchPosting;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface WatchPostingRepository extends JpaRepository<WatchPosting,Long> {
    List<WatchPosting> findByWatchId(Long watchId);
    List<WatchPosting> findByAlertPendingTrue();
    void deleteByWatchId(Long watchId);
}
