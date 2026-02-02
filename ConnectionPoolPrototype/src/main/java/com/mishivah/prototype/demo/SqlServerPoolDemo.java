package com.mishivah.prototype.demo;

import com.mishivah.prototype.pool.SimpleConnectionPool;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Connection Pool Demo using SQL Server running in Finch container.
 *
 * Prerequisites:
 * 1. Start SQL Server: finch run -d --name sqlserver -e "ACCEPT_EULA=Y" -e "MSSQL_SA_PASSWORD=YourStrong@Password123" -p 1433:1433 mcr.microsoft.com/mssql/server:2022-latest
 * 2. Create database and table (see instructions)
 */
public class SqlServerPoolDemo {

    // SQL Server connection settings (running in Finch)
    private static final String JDBC_URL = "jdbc:sqlserver://localhost:1433;databaseName=testdb;encrypt=false;trustServerCertificate=true";
    private static final String USERNAME = "sa";
    private static final String PASSWORD = "YourStrong@Password123";

    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║      CONNECTION POOL DEMO WITH SQL SERVER (FINCH)            ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝\n");

        // Test connection first
        testConnection();

        // Run demos
        demo1_BasicPoolUsage();
        demo2_ConnectionReuse();
        demo3_MultiThreadedAccess();
        demo4_PerformanceComparison();
    }

    /**
     * Test that we can connect to SQL Server
     */
    private static void testConnection() throws Exception {
        System.out.println("Testing connection to SQL Server...");
        try {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
            Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
            System.out.println("SUCCESS: Connected to SQL Server!");
            conn.close();
        } catch (Exception e) {
            System.err.println("FAILED: " + e.getMessage());
            System.err.println("\nMake sure SQL Server is running:");
            System.err.println("  finch run -d --name sqlserver -e \"ACCEPT_EULA=Y\" -e \"MSSQL_SA_PASSWORD=YourStrong@Password123\" -p 1433:1433 mcr.microsoft.com/mssql/server:2022-latest");
            throw e;
        }
    }

    /**
     * DEMO 1: Basic pool usage with SQL Server
     */
    private static void demo1_BasicPoolUsage() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 1: Basic Pool Usage with SQL Server");
        System.out.println("=".repeat(60));

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            2, 5, 10000, 60000
        );

        System.out.println("\n--- Querying existing users table ---");
        Connection conn = pool.borrowConnection();

        try (Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery("SELECT * FROM users");
            System.out.println("\nUsers in database:");
            while (rs.next()) {
                System.out.printf("  ID: %d, Name: %s, Email: %s%n",
                    rs.getInt("id"),
                    rs.getString("name"),
                    rs.getString("email"));
            }
        }

        conn.close(); // Returns to pool

        System.out.println("\n--- Pool Stats ---");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 2: Connection reuse
     */
    private static void demo2_ConnectionReuse() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 2: Connection Reuse (Same connection, multiple queries)");
        System.out.println("=".repeat(60));

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            1, 1, 10000, 60000
        );

        for (int i = 1; i <= 5; i++) {
            System.out.println("\n--- Query " + i + " ---");
            Connection conn = pool.borrowConnection();

            try (Statement stmt = conn.createStatement()) {
                ResultSet rs = stmt.executeQuery("SELECT COUNT(*) as cnt FROM users");
                if (rs.next()) {
                    System.out.println("User count: " + rs.getInt("cnt"));
                }
            }

            conn.close();
        }

        System.out.println("\n--- Final Stats ---");
        System.out.println("Only 1 connection created, but used 5 times!");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 3: Multi-threaded access
     */
    private static void demo3_MultiThreadedAccess() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 3: Multi-Threaded Access (10 threads, 3 connections)");
        System.out.println("=".repeat(60));

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            3, 3, 30000, 60000
        );

        int numThreads = 10;
        CountDownLatch latch = new CountDownLatch(numThreads);
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < numThreads; i++) {
            final int threadNum = i + 1;
            executor.submit(() -> {
                try {
                    Connection conn = pool.borrowConnection();

                    try (Statement stmt = conn.createStatement()) {
                        // Simulate work
                        ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users");
                        rs.next();
                        Thread.sleep(200); // Simulate processing
                    }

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

        long duration = System.currentTimeMillis() - startTime;

        System.out.println("\n--- Results ---");
        System.out.println("10 threads completed in " + duration + "ms");
        System.out.println("With only 3 connections shared!");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

    /**
     * DEMO 4: Performance comparison
     */
    private static void demo4_PerformanceComparison() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 4: Performance - Pool vs No Pool");
        System.out.println("=".repeat(60));

        int iterations = 50;

        // WITHOUT pool
        System.out.println("\n--- WITHOUT Connection Pool ---");
        long startWithout = System.currentTimeMillis();

        for (int i = 0; i < iterations; i++) {
            Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
            try (Statement stmt = conn.createStatement()) {
                stmt.executeQuery("SELECT 1");
            }
            conn.close();
        }

        long timeWithout = System.currentTimeMillis() - startWithout;
        System.out.println(iterations + " queries: " + timeWithout + "ms");

        // WITH pool
        System.out.println("\n--- WITH Connection Pool ---");
        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            5, 10, 10000, 60000
        );

        long startWith = System.currentTimeMillis();

        for (int i = 0; i < iterations; i++) {
            Connection conn = pool.borrowConnection();
            try (Statement stmt = conn.createStatement()) {
                stmt.executeQuery("SELECT 1");
            }
            conn.close();
        }

        long timeWith = System.currentTimeMillis() - startWith;
        System.out.println(iterations + " queries: " + timeWith + "ms");

        // Results
        System.out.println("\n╔══════════════════════════════════════════════════════════╗");
        System.out.println("║                      RESULTS                              ║");
        System.out.println("╠══════════════════════════════════════════════════════════╣");
        System.out.printf("║  Without Pool: %5d ms                                   ║%n", timeWithout);
        System.out.printf("║  With Pool:    %5d ms                                   ║%n", timeWith);
        System.out.printf("║  Speedup:      %.1fx faster!                              ║%n", (double) timeWithout / timeWith);
        System.out.println("╚══════════════════════════════════════════════════════════╝");

        pool.shutdown();
    }
}
