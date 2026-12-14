package com.qpforge.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Runs slow AI work in the background so no web request waits for minutes (proxies cut those off) and the
 * browser can show real progress. Jobs live in memory and are visible only to the user who started them.
 */
@Service
public class JobService {
    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    public static class Job {
        public final String id = java.util.UUID.randomUUID().toString();
        public final Long owner;
        public final Instant created = Instant.now();
        public volatile String status = "RUNNING";
        public volatile String message = "Starting\u2026";
        public volatile Object result;
        public volatile String error;

        Job(Long owner) { this.owner = owner; }
    }

    private final Map<String, Job> jobs = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    public Job submit(Long owner, Function<Consumer<String>, Object> task) {
        Instant cutoff = Instant.now().minus(Duration.ofMinutes(30));
        jobs.values().removeIf(j -> j.created.isBefore(cutoff));
        long running = jobs.values().stream().filter(j -> j.owner.equals(owner) && "RUNNING".equals(j.status)).count();
        if (running >= 2)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "You already have two AI tasks running. Wait for one to finish.");
        Job job = new Job(owner);
        jobs.put(job.id, job);
        pool.submit(() -> {
            try {
                job.result = task.apply(m -> job.message = m);
                job.status = "DONE";
            } catch (ResponseStatusException e) {
                job.error = e.getReason() == null ? "The task failed." : e.getReason();
                job.status = "FAILED";
            } catch (Exception e) {
                log.error("AI job failed", e);
                job.error = "Something went wrong on the server.";
                job.status = "FAILED";
            }
        });
        return job;
    }

    public Job get(String id, Long owner) {
        Job j = jobs.get(id);
        if (j == null || !j.owner.equals(owner))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This task is no longer available. Please start it again.");
        return j;
    }

    @PreDestroy
    void stop() { pool.shutdownNow(); }
}
