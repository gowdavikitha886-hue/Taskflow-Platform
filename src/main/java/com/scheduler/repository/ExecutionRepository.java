package com.scheduler.repository;
import com.scheduler.model.JobExecution;
import com.scheduler.util.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
public interface ExecutionRepository extends JpaRepository<JobExecution, Long> {
    List<JobExecution> findByJobIdOrderByStartedAtDesc(Long jobId);
    List<JobExecution> findTop20ByOrderByStartedAtDesc();
    long countByStatus(JobStatus status);
    @Query("select e from JobExecution e join fetch e.job order by e.startedAt desc")
    List<JobExecution> findAllWithJob();
    @Query("select e from JobExecution e join fetch e.job where e.status = :status order by e.startedAt desc")
    List<JobExecution> findByStatusWithJob(@Param("status") JobStatus status);
    @Query("select avg(e.duration) from JobExecution e where e.duration is not null")
    Double averageDuration();
    @Query("select count(e) from JobExecution e where e.startedAt >= :since")
    long countSince(@Param("since") LocalDateTime since);
    @Query("select e from JobExecution e where e.startedAt >= :since")
    List<JobExecution> findSince(@Param("since") LocalDateTime since);
}
