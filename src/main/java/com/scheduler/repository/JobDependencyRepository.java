package com.scheduler.repository;
import com.scheduler.model.JobDependency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
public interface JobDependencyRepository extends JpaRepository<JobDependency, Long> {
    List<JobDependency> findByJobId(Long jobId);
    List<JobDependency> findByDependsOnId(Long jobId);
    @Query("select d from JobDependency d join fetch d.job join fetch d.dependsOn")
    List<JobDependency> findAllWithJobs();
    boolean existsByJobIdAndDependsOnId(Long jobId, Long dependsOnId);
    @Query("select count(d) from JobDependency d where d.job.id = :jobId and d.required = true")
    long countRequired(@Param("jobId") Long jobId);
}
