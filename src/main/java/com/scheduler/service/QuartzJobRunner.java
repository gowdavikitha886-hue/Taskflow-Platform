package com.scheduler.service;

import com.scheduler.model.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.stereotype.Component;

@Component
public class QuartzJobRunner extends QuartzJobBean {
    private final JobService jobService;

    public QuartzJobRunner(JobService jobService) {
        this.jobService = jobService;
    }

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        Long jobId = context.getMergedJobDataMap().getLong("jobId");
        try {
            jobService.triggerScheduledExecution(jobId);
        } catch (Exception e) {
            throw new JobExecutionException(e);
        }
    }
}
