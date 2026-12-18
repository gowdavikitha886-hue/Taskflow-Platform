package com.scheduler;

import com.scheduler.model.Job;
import com.scheduler.util.CronUtils;
import com.scheduler.util.JobPriority;
import com.scheduler.util.JobValidator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CronUtilsTest {
    @Test
    void validatesCommonCron() {
        assertTrue(CronUtils.isValid("*/5 * * * *"));
        assertTrue(CronUtils.isValid("0 2 * * *"));
        assertFalse(CronUtils.isValid("bad cron"));
    }

    @Test
    void describesCron() {
        assertEquals("Every 5 minutes", CronUtils.describe("*/5 * * * *"));
        assertTrue(CronUtils.describe("0 2 * * *").toLowerCase().contains("daily"));
    }

    @Test
    void validatorRejectsBadJob() {
        JobValidator v = new JobValidator();
        Job j = new Job();
        j.setName("ab");
        j.setCronExpression("bad");
        j.setPriority(JobPriority.HIGH);
        j.setJobType("REPORT_GENERATION");
        assertNotNull(v.validate(j));
    }
}
