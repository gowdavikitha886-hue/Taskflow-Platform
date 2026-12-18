package com.scheduler.repository;
import com.scheduler.model.JobLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
public interface LogRepository extends JpaRepository<JobLog, Long> {
    List<JobLog> findByExecutionIdOrderByTimestampAsc(Long executionId);
    List<JobLog> findTop200ByOrderByTimestampDesc();
    @Query("select l from JobLog l join fetch l.execution e join fetch e.job order by l.timestamp desc")
    List<JobLog> findRecentWithContext();
    void deleteByExecutionId(Long executionId);
}
