package com.scheduler.model;

import jakarta.persistence.*;

@Entity
@Table(name = "job_dependencies")
public class JobDependency {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "depends_on_job_id", nullable = false)
    private Job dependsOn;
    @Column(name = "is_required")
    private boolean required = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Job getJob() { return job; }
    public void setJob(Job job) { this.job = job; }
    public Job getDependsOn() { return dependsOn; }
    public void setDependsOn(Job dependsOn) { this.dependsOn = dependsOn; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
}
