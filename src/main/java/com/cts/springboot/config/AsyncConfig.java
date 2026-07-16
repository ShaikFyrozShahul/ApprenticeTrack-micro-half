package com.cts.springboot.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables {@code @Async} execution so notification writes run off the request
 * thread (Module 4.8 – notifications are created asynchronously).
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
