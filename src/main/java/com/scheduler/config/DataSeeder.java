package com.scheduler.config;

import com.scheduler.model.*;
import com.scheduler.repository.*;
import com.scheduler.service.JobService;
import com.scheduler.service.UserService;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobPriority;
import com.scheduler.util.JobStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

@Configuration
public class DataSeeder {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    @Bean
    CommandLineRunner seedData(UserService userService, JobRepository jobRepository, TemplateRepository templateRepository,
                               JobService jobService, ExecutionRepository executionRepository, NotificationRepository notificationRepository,
                               @Value("${app.seed.enabled:true}") boolean seedEnabled) {
        return args -> {
            if (!seedEnabled) return;

            if (userService.count() == 0) {
                log.info("Seeding demo users...");
                userService.register("Admin User", "admin@scheduler.com", "Admin@123", "ADMIN");
                userService.register("Olivia Operator", "operator@scheduler.com", "Operator@123", "OPERATOR");
                userService.register("Victor Viewer", "viewer@scheduler.com", "Viewer@123", "VIEWER");
            }

            if (templateRepository.count() == 0) {
                JobTemplate t1 = new JobTemplate();
                t1.setName("Nightly Database Backup");
                t1.setDescription("Simulated database backup job for nightly maintenance.");
                t1.setJobType("DB_BACKUP_SIM");
                t1.setCronExpression("0 2 * * *");
                t1.setPriority("HIGH");
                t1.setTaskConfig("target=primary-db");
                t1.setMaxRetries(2);
                t1.setTimeoutSeconds(120);
                templateRepository.save(t1);

                JobTemplate t2 = new JobTemplate();
                t2.setName("Hourly Health Check");
                t2.setDescription("Checks an API endpoint and records status.");
                t2.setJobType("API_HEALTH_CHECK");
                t2.setCronExpression("0 * * * *");
                t2.setPriority("MEDIUM");
                t2.setTaskConfig("url=https://httpbin.org/status/200");
                t2.setMaxRetries(1);
                t2.setTimeoutSeconds(30);
                templateRepository.save(t2);
            }

            if (jobRepository.count() == 0) {
                User admin = userService.findByEmail("admin@scheduler.com").orElse(null);
                User operator = userService.findByEmail("operator@scheduler.com").orElse(null);

                Job j1 = makeJob("Nightly DB Backup", "Simulates a nightly database backup with compression.", "0 2 * * *",
                        JobPriority.HIGH, "DB_BACKUP_SIM", "target=primary-db", admin, 2, 120);
                Job j2 = makeJob("API Health Monitor", "Checks platform health endpoint every 5 minutes.", "*/5 * * * *",
                        JobPriority.HIGH, "API_HEALTH_CHECK", "url=https://httpbin.org/status/200", admin, 2, 30);
                Job j3 = makeJob("Daily Sales Report", "Generates the daily sales operations report.", "0 9 * * *",
                        JobPriority.MEDIUM, "REPORT_GENERATION", "report=Daily Sales", operator, 1, 90);
                Job j4 = makeJob("CRM Data Sync", "Synchronizes CRM records to the warehouse.", "0 */6 * * *",
                        JobPriority.MEDIUM, "DATA_SYNC_SIM", "source=CRM;target=Warehouse", operator, 3, 120);
                Job j5 = makeJob("Weekly Email Digest", "Sends a weekly summary notification.", "0 8 * * 1",
                        JobPriority.LOW, "EMAIL_NOTIFICATION_SIM", "recipient=team@example.com", admin, 1, 60);

                jobService.save(j1);
                jobService.save(j2);
                jobService.save(j3);
                jobService.save(j4);
                jobService.save(j5);

                // Seed a couple of historical executions for charts
                seedExecution(executionRepository, notificationRepository, j1, JobStatus.COMPLETED, 3200, 240);
                seedExecution(executionRepository, notificationRepository, j1, JobStatus.COMPLETED, 2800, 180);
                seedExecution(executionRepository, notificationRepository, j2, JobStatus.COMPLETED, 1200, 60);
                seedExecution(executionRepository, notificationRepository, j2, JobStatus.FAILED, 5000, 30);
                seedExecution(executionRepository, notificationRepository, j3, JobStatus.COMPLETED, 4200, 300);
                seedExecution(executionRepository, notificationRepository, j4, JobStatus.FAILED, 2100, 120);
                j1.setLastExecutionTime(LocalDateTime.now().minusHours(6)); j1.setStatus(JobStatus.SCHEDULED);
                j2.setLastExecutionTime(LocalDateTime.now().minusMinutes(10)); j2.setStatus(JobStatus.SCHEDULED);
                j3.setLastExecutionTime(LocalDateTime.now().minusDays(1)); j3.setStatus(JobStatus.SCHEDULED);
                j4.setLastExecutionTime(LocalDateTime.now().minusHours(3)); j4.setStatus(JobStatus.FAILED);
                jobRepository.save(j1); jobRepository.save(j2); jobRepository.save(j3); jobRepository.save(j4);

                Notification n = new Notification();
                n.setTitle("Welcome to Task Scheduler");
                n.setMessage("Your platform is ready. Demo jobs and schedules have been configured.");
                n.setType("INFO");
                n.setStatus("UNREAD");
                n.setRecipient("admin@scheduler.com");
                notificationRepository.save(n);
            }

            // always sync schedules on startup (restores Quartz in-memory triggers)
            try {
                jobService.syncAllSchedules();
                log.info("Job schedules synchronized on startup.");
            } catch (Exception e) {
                log.warn("Schedule sync on startup failed: {}", e.getMessage());
            }
        };
    }

    private Job makeJob(String name, String desc, String cron, JobPriority priority, String type, String config, User owner, int retries, int timeout) {
        Job j = new Job();
        j.setName(name);
        j.setDescription(desc);
        j.setCronExpression(cron);
        j.setPriority(priority);
        j.setJobType(type);
        j.setTaskConfig(config);
        j.setCreatedBy(owner);
        j.setMaxRetries(retries);
        j.setTimeoutSeconds(timeout);
        j.setEnabled(true);
        j.setStatus(JobStatus.SCHEDULED);
        j.setNextExecutionTime(CronUtils.nextExecution(cron));
        return j;
    }

    private void seedExecution(ExecutionRepository executionRepository, NotificationRepository notificationRepository,
                               Job job, JobStatus status, long durationMs, int minutesAgo) {
        JobExecution ex = new JobExecution();
        ex.setJob(job);
        ex.setStartedAt(LocalDateTime.now().minusMinutes(minutesAgo).minusSeconds(durationMs / 1000));
        ex.setCompletedAt(LocalDateTime.now().minusMinutes(minutesAgo));
        ex.setDuration(durationMs);
        ex.setStatus(status);
        ex.setExitCode(status == JobStatus.COMPLETED ? 0 : 1);
        ex.setExecutor("SCHEDULER");
        ex.setAttemptNumber(1);
        if (status == JobStatus.FAILED) ex.setErrorMessage("Simulated failure for demo data.");
        executionRepository.save(ex);
    }
}
