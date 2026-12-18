package com.scheduler.repository;
import com.scheduler.model.JobTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TemplateRepository extends JpaRepository<JobTemplate, Long> { }
