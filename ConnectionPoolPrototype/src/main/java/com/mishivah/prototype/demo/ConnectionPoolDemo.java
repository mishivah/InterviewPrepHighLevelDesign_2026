package com.mishivah.prototype.demo;

import com.mishivah.prototype.pool.SimpleConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Demonstration of connection pool behavior.
 *
 * This demo shows:
 * 1. How connections are reused instead of created each time
 * 2. How multiple threads share the pool
 * 3. What happens when pool is exhausted (waiting behavior)
 * 4. Performance comparison: with pool vs without pool
 */
public class ConnectionPoolDemo {

    // Using H2 in-memory database for easy demo
    private static final String JDBC_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private static final String USERNAME = "sa";
    private static final String PASSWORD = "";

    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║           CONNECTION POOL PROTOTYPE DEMONSTRATION             ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝\n");

        // Run all demonstrations
        demo1_BasicPoolUsage();
        demo2_ConnectionReuse();
        demo3_MultiThreadedAccess();
        demo4_PoolExhaustion();
        demo5_PerformanceComparison();
    }

    /**
     * DEMO 1: Basic pool usage - borrow and return
     */
    private static void demo1_BasicPoolUsage() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 1: Basic Connection Pool Usage");
        System.out.println("=".repeat(60));
        System.out.println("Shows how to borrow a connection, use it, and return it.\n");

        // Create pool with min=2, max=5 connections
        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            2,      // minPoolSize - start with 2 connections
            5,      // maxPoolSize - never exceed 5
            5000,   // connectionTimeoutMs - wait max 5 seconds
            30000   // maxIdleTimeMs - close idle connections after 30 seconds
        );

        System.out.println("\n--- Borrowing a connection ---");
        Connection conn = pool.borrowConnection();

        // Use the connection
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS users (id INT PRIMARY KEY, name VARCHAR(100))");
            stmt.execute("INSERT INTO users VALUES (1, 'Alice')");

            ResultSet rs = stmt.executeQuery("SELECT * FROM users");
            while (rs.next()) {
                System.out.println("Query result: id=" + rs.getInt("id") + ", name=" + rs.getString("name"));
            }
        }

        System.out.println("\n--- Returning connection (calling close()) ---");
        conn.close(); // This returns it to pool, doesn't actually close it!

        System.out.println("\n--- Pool stats after demo ---");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 2: Connection Reuse - same connection used multiple times
     */
    private static void demo2_ConnectionReuse() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 2: Connection Reuse");
        System.out.println("=".repeat(60));
        System.out.println("Watch how the SAME connection is borrowed and returned multiple times.\n");

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD, 1, 1, 5000, 30000
        );

        for (int i = 1; i <= 5; i++) {
            System.out.println("\n--- Iteration " + i + " ---");
            Connection conn = pool.borrowConnection();

            // Simulate some work
            Thread.sleep(100);

            conn.close(); // Return to pool
        }

        System.out.println("\n--- Final Stats ---");
        System.out.println("Notice: Only 1 connection was created, but borrowed 5 times!");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 3: Multi-threaded access - multiple threads sharing the pool
     */
    private static void demo3_MultiThreadedAccess() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 3: Multi-Threaded Access");
        System.out.println("=".repeat(60));
        System.out.println("10 threads compete for 3 connections.\n");

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD, 3, 3, 10000, 30000
        );

        int numThreads = 10;
        CountDownLatch latch = new CountDownLatch(numThreads);
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);

        for (int i = 0; i < numThreads; i++) {
            final int threadNum = i + 1;
            executor.submit(() -> {
                try {
                    Connection conn = pool.borrowConnection();
                    // Simulate database work
                    Thread.sleep(200);
                    conn.close();
                } catch (Exception e) {
                    System.err.println("Thread " + threadNum + " error: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        System.out.println("\n--- Final Stats ---");
        System.out.println("10 threads shared 3 connections!");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 4: Pool Exhaustion - what happens when all connections are in use
     */
    private static void demo4_PoolExhaustion() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 4: Pool Exhaustion");
        System.out.println("=".repeat(60));
        System.out.println("Shows timeout when pool is empty and all connections are busy.\n");

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD, 2, 2, 2000, 30000
        );

        // Borrow all connections
        Connection conn1 = pool.borrowConnection();
        Connection conn2 = pool.borrowConnection();

        System.out.println("\nAll 2 connections are now in use!");
        System.out.println("Trying to borrow a 3rd connection (will timeout after 2 seconds)...\n");

        // Try to get a third connection in a separate thread
        Thread timeoutThread = new Thread(() -> {
            try {
                long start = System.currentTimeMillis();
                pool.borrowConnection(); // This will timeout
            } catch (Exception e) {
                System.out.println("EXPECTED ERROR: " + e.getMessage());
            }
        });

        timeoutThread.start();
        timeoutThread.join();

        // Return connections
        conn1.close();
        conn2.close();

        System.out.println("\n--- Stats ---");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 5: Performance comparison - with pool vs without pool
     */
    private static void demo5_PerformanceComparison() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 5: Performance Comparison");
        System.out.println("=".repeat(60));
        System.out.println("Compare: Creating new connections vs using a pool.\n");

        int iterations = 100;

        // WITHOUT connection pool - create new connection each time
        System.out.println("--- WITHOUT Connection Pool ---");
        long startWithout = System.currentTimeMillis();

        for (int i = 0; i < iterations; i++) {
            Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("SELECT 1");
            }
            conn.close(); // Actually closes the connection
        }

        long timeWithout = System.currentTimeMillis() - startWithout;
        System.out.println("Time for " + iterations + " operations: " + timeWithout + "ms");

        // WITH connection pool - reuse connections
        System.out.println("\n--- WITH Connection Pool ---");
        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD, 5, 10, 5000, 30000
        );

        long startWith = System.currentTimeMillis();

        for (int i = 0; i < iterations; i++) {
            Connection conn = pool.borrowConnection();
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("SELECT 1");
            }
            conn.close(); // Returns to pool (doesn't close)
        }

        long timeWith = System.currentTimeMillis() - startWith;
        System.out.println("Time for " + iterations + " operations: " + timeWith + "ms");

        // Results
        System.out.println("\n╔══════════════════════════════════════════════════════════╗");
        System.out.println("║ RESULTS                                                    ║");
        System.out.println("╠══════════════════════════════════════════════════════════╣");
        System.out.printf("║ Without Pool: %5d ms                                     ║%n", timeWithout);
        System.out.printf("║ With Pool:    %5d ms                                     ║%n", timeWith);
        System.out.printf("║ Improvement:  %.1fx faster!                                ║%n", (double) timeWithout / timeWith);
        System.out.println("╚══════════════════════════════════════════════════════════╝");

        pool.shutdown();
    }
}
