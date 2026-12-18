package com.scheduler.util;

import com.scheduler.model.Job;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class JobValidator {
    public String validate(Job job) {
        if (job == null) return "Job is required.";
        if (!StringUtils.hasText(job.getName()) || job.getName().length() < 3) return "Job name must be at least 3 characters.";
        if (!StringUtils.hasText(job.getCronExpression())) return "Cron expression is required.";
        if (!CronUtils.isValid(job.getCronExpression())) return "Invalid cron expression. Use 5-field cron (e.g. */5 * * * *) or Quartz 6-field cron.";
        if (job.getPriority() == null) return "Priority is required.";
        if (job.getMaxRetries() < 0 || job.getMaxRetries() > 10) return "Max retries must be between 0 and 10.";
        if (job.getTimeoutSeconds() < 5 || job.getTimeoutSeconds() > 3600) return "Timeout must be between 5 and 3600 seconds.";
        if (!StringUtils.hasText(job.getJobType())) return "Job type is required.";
        return null;
    }
}
