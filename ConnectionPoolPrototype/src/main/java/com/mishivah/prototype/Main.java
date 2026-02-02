package com.mishivah.prototype;

import com.mishivah.prototype.demo.ConnectionPoolDemo;
import com.mishivah.prototype.demo.PostgresPoolDemo;
import com.mishivah.prototype.spring.ConnectionPoolSpringApplication;

import java.util.Scanner;

/**
 * Main entry point for the Connection Pool Prototype.
 *
 * This project demonstrates:
 * 1. How connection pools work internally (custom implementation)
 * 2. How to use HikariCP with Spring Boot (production approach)
 * 3. Both H2 (in-memory) and PostgreSQL (via Finch container)
 */
public class Main {

    public static void main(String[] args) {
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════╗");
        System.out.println("║         CONNECTION POOL PROTOTYPE - LEARNING PROJECT         ║");
        System.out.println("╚══════════════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("This project demonstrates how database connection pools work.");
        System.out.println();
        System.out.println("Choose a demo to run:");
        System.out.println();
        System.out.println("  1. Custom Pool Demo (H2 In-Memory)");
        System.out.println("     - Shows internal workings of a connection pool");
        System.out.println("     - No external database needed");
        System.out.println();
        System.out.println("  2. Custom Pool Demo (PostgreSQL via Finch)");
        System.out.println("     - Same demo but connects to real PostgreSQL");
        System.out.println("     - Requires: finch run postgres container");
        System.out.println();
        System.out.println("  3. Spring Boot + HikariCP (H2)");
        System.out.println("     - Production-grade connection pooling");
        System.out.println("     - REST API with pool statistics");
        System.out.println();
        System.out.println("  4. Spring Boot + HikariCP (PostgreSQL)");
        System.out.println("     - Same as above but with PostgreSQL");
        System.out.println("     - Requires: finch run postgres container");
        System.out.println();
        System.out.print("Enter choice (1-4): ");

        try (Scanner scanner = new Scanner(System.in)) {
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> {
                    System.out.println("\nStarting Custom Pool Demo (H2)...\n");
                    ConnectionPoolDemo.main(args);
                }
                case "2" -> {
                    System.out.println("\nStarting Custom Pool Demo (PostgreSQL)...\n");
                    PostgresPoolDemo.main(args);
                }
                case "3" -> {
                    System.out.println("\nStarting Spring Boot (H2)...\n");
                    ConnectionPoolSpringApplication.main(args);
                }
                case "4" -> {
                    System.out.println("\nStarting Spring Boot (PostgreSQL)...\n");
                    System.setProperty("spring.profiles.active", "postgres");
                    ConnectionPoolSpringApplication.main(args);
                }
                default -> {
                    System.out.println("\nInvalid choice. Running H2 Demo.\n");
                    ConnectionPoolDemo.main(args);
                }
            }
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
