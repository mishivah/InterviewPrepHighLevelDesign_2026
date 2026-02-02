package com.mishivah.prototype.demo;

import com.mishivah.prototype.pool.SimpleConnectionPool;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Connection Pool Demo using PostgreSQL running in Finch container.
 *
 * Start PostgreSQL:
 *   finch run -d --name postgres -e "POSTGRES_USER=postgres" -e "POSTGRES_PASSWORD=postgres123" -e "POSTGRES_DB=testdb" -p 5432:5432 postgres:16
 */
public class PostgresPoolDemo {

    private static final String JDBC_URL = "jdbc:postgresql://localhost:5432/testdb";
    private static final String USERNAME = "postgres";
    private static final String PASSWORD = "postgres123";

    public static void main(String[] args) throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║      CONNECTION POOL DEMO WITH POSTGRESQL (FINCH)            ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝\n");

        // Test connection first
        testConnection();

        // Setup table
        setupDatabase();

        // Run demos
        demo1_BasicPoolUsage();
        demo2_ConnectionReuse();
        demo3_MultiThreadedAccess();
        demo4_PerformanceComparison();
    }

    private static void testConnection() throws Exception {
        System.out.println("Testing connection to PostgreSQL...");
        try {
            Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);
            System.out.println("SUCCESS: Connected to PostgreSQL!");
            conn.close();
        } catch (Exception e) {
            System.err.println("FAILED: " + e.getMessage());
            System.err.println("\nMake sure PostgreSQL is running:");
            System.err.println("  finch run -d --name postgres -e \"POSTGRES_USER=postgres\" -e \"POSTGRES_PASSWORD=postgres123\" -e \"POSTGRES_DB=testdb\" -p 5432:5432 postgres:16");
            throw e;
        }
    }

    private static void setupDatabase() throws Exception {
        System.out.println("\nSetting up database table...");
        Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, USERNAME, PASSWORD);

        try (Statement stmt = conn.createStatement()) {
            // Create table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id SERIAL PRIMARY KEY,
                    name VARCHAR(100) NOT NULL,
                    email VARCHAR(100),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
            """);

            // Check if empty and insert sample data
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users");
            rs.next();
            if (rs.getInt(1) == 0) {
                stmt.execute("INSERT INTO users (name, email) VALUES ('Alice', 'alice@example.com')");
                stmt.execute("INSERT INTO users (name, email) VALUES ('Bob', 'bob@example.com')");
                stmt.execute("INSERT INTO users (name, email) VALUES ('Charlie', 'charlie@example.com')");
                System.out.println("Sample data inserted.");
            }
        }
        conn.close();
        System.out.println("Database setup complete.\n");
    }

    private static void demo1_BasicPoolUsage() throws Exception {
        System.out.println("\n" + "=".repeat(60));
        System.out.println("DEMO 1: Basic Pool Usage with PostgreSQL");
        System.out.println("=".repeat(60));

        SimpleConnectionPool pool = new SimpleConnectionPool(
            JDBC_URL, USERNAME, PASSWORD,
            2, 5, 10000, 60000
        );

        System.out.println("\n--- Querying users table ---");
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

        conn.close();

        System.out.println("\n--- Pool Stats ---");
        System.out.println(pool.getStats());

        pool.shutdown();
    }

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
                        ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users");
                        rs.next();
                        Thread.sleep(200);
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
        double speedup = (double) timeWithout / timeWith;
        System.out.println("\n╔══════════════════════════════════════════════════════════╗");
        System.out.println("║                      RESULTS                              ║");
        System.out.println("╠══════════════════════════════════════════════════════════╣");
        System.out.printf("║  Without Pool: %5d ms                                   ║%n", timeWithout);
        System.out.printf("║  With Pool:    %5d ms                                   ║%n", timeWith);
        System.out.printf("║  Speedup:      %.1fx faster!                              ║%n", speedup);
        System.out.println("╚══════════════════════════════════════════════════════════╝");

        pool.shutdown();
    }
}
