package com.scheduler.repository;
import com.scheduler.model.ScheduledJob;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ScheduledJobRepository extends JpaRepository<ScheduledJob, Long> {
    List<ScheduledJob> findByJobIdOrderByScheduledTimeDesc(Long jobId);
}
