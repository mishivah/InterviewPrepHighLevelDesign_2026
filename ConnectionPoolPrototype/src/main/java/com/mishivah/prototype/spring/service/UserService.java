package com.mishivah.prototype.spring.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service demonstrating database operations using JdbcTemplate.
 *
 * JdbcTemplate automatically:
 * 1. Borrows a connection from the pool
 * 2. Executes the query
 * 3. Returns the connection to the pool
 *
 * You don't need to manage connections manually!
 */
@Service
public class UserService {

    private final JdbcTemplate jdbcTemplate;

    @Value("${spring.profiles.active:default}")
    private String activeProfile;

    @Autowired
    public UserService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Initialize the database table on startup.
     * Handles both H2 (default) and SQL Server.
     */
    @PostConstruct
    public void init() {
        System.out.println("[SERVICE] Initializing users table...");
        System.out.println("[SERVICE] Active profile: " + activeProfile);

        if ("sqlserver".equals(activeProfile)) {
            initSqlServer();
        } else if ("postgres".equals(activeProfile)) {
            initPostgres();
        } else {
            initH2();
        }
    }

    private void initH2() {
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS users (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                name VARCHAR(100) NOT NULL,
                email VARCHAR(100),
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
        """);

        // Insert sample data if empty
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        if (count != null && count == 0) {
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Alice", "alice@example.com");
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Bob", "bob@example.com");
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Charlie", "charlie@example.com");
            System.out.println("[SERVICE] Sample data inserted (H2)");
        }
    }

    private void initPostgres() {
        try {
            // Try to access existing table
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
            System.out.println("[SERVICE] PostgreSQL table 'users' found with " + count + " rows");
        } catch (Exception e) {
            System.out.println("[SERVICE] Creating users table in PostgreSQL...");
            jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id SERIAL PRIMARY KEY,
                    name VARCHAR(100) NOT NULL,
                    email VARCHAR(100),
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                )
            """);

            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Alice", "alice@example.com");
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Bob", "bob@example.com");
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Charlie", "charlie@example.com");
            System.out.println("[SERVICE] Sample data inserted (PostgreSQL)");
        }
    }

    private void initSqlServer() {
        // For SQL Server, table should already exist (created via finch exec)
        // Just verify we can access it
        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
            System.out.println("[SERVICE] SQL Server table 'users' found with " + count + " rows");
        } catch (Exception e) {
            System.out.println("[SERVICE] Creating users table in SQL Server...");
            jdbcTemplate.execute("""
                IF NOT EXISTS (SELECT * FROM sys.tables WHERE name = 'users')
                CREATE TABLE users (
                    id INT IDENTITY(1,1) PRIMARY KEY,
                    name NVARCHAR(100) NOT NULL,
                    email NVARCHAR(100),
                    created_at DATETIME DEFAULT GETDATE()
                )
            """);

            // Insert sample data
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Alice", "alice@example.com");
            jdbcTemplate.update("INSERT INTO users (name, email) VALUES (?, ?)", "Bob", "bob@example.com");
            System.out.println("[SERVICE] Sample data inserted (SQL Server)");
        }
    }

    public List<Map<String, Object>> getAllUsers() {
        System.out.println("[SERVICE] Fetching all users (connection borrowed from pool)");
        return jdbcTemplate.queryForList("SELECT * FROM users ORDER BY id");
    }

    public Optional<Map<String, Object>> getUserById(Long id) {
        System.out.println("[SERVICE] Fetching user " + id + " (connection borrowed from pool)");
        List<Map<String, Object>> results = jdbcTemplate.queryForList(
            "SELECT * FROM users WHERE id = ?", id
        );
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    public Map<String, Object> createUser(String name, String email) {
        System.out.println("[SERVICE] Creating user: " + name + " (connection borrowed from pool)");

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO users (name, email) VALUES (?, ?)",
                Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, name);
            ps.setString(2, email);
            return ps;
        }, keyHolder);

        Long id = keyHolder.getKey().longValue();
        return getUserById(id).orElseThrow();
    }

    public void deleteUser(Long id) {
        System.out.println("[SERVICE] Deleting user " + id + " (connection borrowed from pool)");
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
    }
}
