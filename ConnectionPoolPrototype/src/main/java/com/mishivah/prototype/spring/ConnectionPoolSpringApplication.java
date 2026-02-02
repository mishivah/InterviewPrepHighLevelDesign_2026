package com.mishivah.prototype.spring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot Application demonstrating HikariCP connection pooling.
 *
 * Spring Boot uses HikariCP as the default connection pool.
 * No explicit configuration needed - it "just works"!
 *
 * Run this application and use the REST API to see pool behavior:
 * - GET  /api/users          - List all users
 * - POST /api/users          - Create a user
 * - GET  /api/pool/stats     - View HikariCP pool statistics
 * - GET  /api/pool/simulate  - Simulate load to see pool behavior
 */
@SpringBootApplication
public class ConnectionPoolSpringApplication {

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║      SPRING BOOT + HIKARICP CONNECTION POOL DEMO             ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("Starting Spring Boot application...");
        System.out.println("HikariCP will automatically manage the connection pool.");
        System.out.println();
        System.out.println("Available endpoints:");
        System.out.println("  GET  http://localhost:8080/api/users");
        System.out.println("  POST http://localhost:8080/api/users");
        System.out.println("  GET  http://localhost:8080/api/pool/stats");
        System.out.println("  GET  http://localhost:8080/api/pool/simulate?threads=10&duration=5");
        System.out.println();

        SpringApplication.run(ConnectionPoolSpringApplication.class, args);
    }
}
