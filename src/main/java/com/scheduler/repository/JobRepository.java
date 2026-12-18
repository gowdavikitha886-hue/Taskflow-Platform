package com.scheduler.repository;
import com.scheduler.model.Job;
import com.scheduler.util.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
public interface JobRepository extends JpaRepository<Job, Long> {
    long countByStatus(JobStatus status);
    List<Job> findByStatus(JobStatus status);
    List<Job> findTop5ByOrderByCreatedAtDesc();
    @Query("select j from Job j left join fetch j.createdBy order by j.createdAt desc")
    List<Job> findAllWithCreator();
}
