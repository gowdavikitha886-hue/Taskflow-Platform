package com.scheduler.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "job_logs")
public class JobLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "execution_id", nullable = false)
    private JobExecution execution;
    @Column(name = "log_level", nullable = false)
    private String logLevel; // INFO, WARN, ERROR, DEBUG
    @Column(length = 4000, nullable = false)
    private String message;
    @Column(nullable = false)
    private LocalDateTime timestamp = LocalDateTime.now();
    private String source = "SYSTEM";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public JobExecution getExecution() { return execution; }
    public void setExecution(JobExecution execution) { this.execution = execution; }
    public String getLogLevel() { return logLevel; }
    public void setLogLevel(String logLevel) { this.logLevel = logLevel; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
