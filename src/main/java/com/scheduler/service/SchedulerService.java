package com.scheduler.service;

import org.springframework.stereotype.Service;

@Service
public class SchedulerService {
    private final JobService jobService;
    public SchedulerService(JobService jobService) { this.jobService = jobService; }
    public void syncAll() { jobService.syncAllSchedules(); }
}
