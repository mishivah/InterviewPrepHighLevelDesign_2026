package com.mishivah.prototype.spring.controller;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Controller for viewing and testing HikariCP pool statistics.
 *
 * This is useful for understanding how the pool behaves under load.
 */
@RestController
@RequestMapping("/api/pool")
public class PoolStatsController {

    private final HikariDataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public PoolStatsController(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = (HikariDataSource) dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Get current pool statistics.
     * This shows you exactly what's happening in the pool.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getPoolStats() {
        HikariPoolMXBean poolMXBean = dataSource.getHikariPoolMXBean();

        Map<String, Object> stats = new HashMap<>();
        stats.put("poolName", dataSource.getPoolName());
        stats.put("maximumPoolSize", dataSource.getMaximumPoolSize());
        stats.put("minimumIdle", dataSource.getMinimumIdle());

        if (poolMXBean != null) {
            stats.put("activeConnections", poolMXBean.getActiveConnections());
            stats.put("idleConnections", poolMXBean.getIdleConnections());
            stats.put("totalConnections", poolMXBean.getTotalConnections());
            stats.put("threadsAwaitingConnection", poolMXBean.getThreadsAwaitingConnection());
        }

        stats.put("connectionTimeout", dataSource.getConnectionTimeout());
        stats.put("idleTimeout", dataSource.getIdleTimeout());
        stats.put("maxLifetime", dataSource.getMaxLifetime());

        return ResponseEntity.ok(stats);
    }

    /**
     * Simulate load on the pool to see how it handles concurrent requests.
     *
     * @param threads Number of concurrent threads (default 10)
     * @param durationSeconds How long each thread holds the connection (default 2)
     */
    @GetMapping("/simulate")
    public ResponseEntity<Map<String, Object>> simulateLoad(
            @RequestParam(defaultValue = "10") int threads,
            @RequestParam(defaultValue = "2") int durationSeconds) {

        Map<String, Object> result = new HashMap<>();
        result.put("simulationStarted", true);
        result.put("threads", threads);
        result.put("durationPerThread", durationSeconds + " seconds");

        // Record stats before
        HikariPoolMXBean poolMXBean = dataSource.getHikariPoolMXBean();
        result.put("poolSizeBefore", poolMXBean != null ? poolMXBean.getTotalConnections() : "unknown");

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < threads; i++) {
            final int threadNum = i + 1;
            executor.submit(() -> {
                try {
                    // Get a connection from pool
                    jdbcTemplate.queryForObject("SELECT 1", Integer.class);

                    // Hold the connection (simulate work)
                    Thread.sleep(durationSeconds * 1000L);

                    System.out.println("[SIMULATE] Thread " + threadNum + " completed");
                } catch (Exception e) {
                    System.err.println("[SIMULATE] Thread " + threadNum + " failed: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            // Wait for all threads with timeout
            boolean completed = latch.await(30, TimeUnit.SECONDS);
            long duration = System.currentTimeMillis() - startTime;

            result.put("completed", completed);
            result.put("totalDuration", duration + "ms");
            result.put("poolSizeAfter", poolMXBean != null ? poolMXBean.getTotalConnections() : "unknown");
        } catch (InterruptedException e) {
            result.put("error", "Interrupted");
        }

        executor.shutdown();
        return ResponseEntity.ok(result);
    }

    /**
     * Health check that verifies pool is working.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> health = new HashMap<>();

        try {
            // Try to get a connection and execute a query
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            health.put("status", "UP");
            health.put("databaseReachable", true);
            health.put("poolRunning", dataSource.isRunning());
        } catch (Exception e) {
            health.put("status", "DOWN");
            health.put("error", e.getMessage());
        }

        return ResponseEntity.ok(health);
    }
}
