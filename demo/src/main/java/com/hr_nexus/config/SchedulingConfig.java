package com.hr_nexus.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Turns on @Scheduled jobs (SSE heartbeat and daily reminders).
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
