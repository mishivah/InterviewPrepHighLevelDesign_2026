package com.mishivah.prototype.spring.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;

/**
 * Configuration showing how to customize HikariCP pool settings.
 *
 * This is the DEFAULT config using H2 in-memory database.
 * For SQL Server, use profile: -Dspring.profiles.active=sqlserver
 */
@Configuration
@Profile({"default", "h2"})
public class DataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource() {
        HikariDataSource dataSource = new HikariDataSource();

        // ============ Database Connection Settings ============
        dataSource.setJdbcUrl("jdbc:h2:mem:springdb;DB_CLOSE_DELAY=-1");
        dataSource.setUsername("sa");
        dataSource.setPassword("");
        dataSource.setDriverClassName("org.h2.Driver");

        // ============ Pool Size Settings ============

        // Minimum idle connections to maintain in the pool
        // Think of this as "always have at least X connections ready"
        dataSource.setMinimumIdle(2);

        // Maximum connections the pool will create
        // This is the MOST IMPORTANT setting - too high can overload your database!
        // Rule of thumb: connections = (core_count * 2) + effective_spindle_count
        // For most applications, 10-20 is usually enough
        dataSource.setMaximumPoolSize(10);

        // ============ Timeout Settings ============

        // How long to wait for a connection from the pool
        // If exceeded, SQLException is thrown
        dataSource.setConnectionTimeout(30000); // 30 seconds

        // Maximum time a connection can sit idle in the pool
        // Connections idle longer than this are removed (if above minimumIdle)
        dataSource.setIdleTimeout(600000); // 10 minutes

        // Maximum lifetime of a connection in the pool
        // Prevents using stale connections
        dataSource.setMaxLifetime(1800000); // 30 minutes

        // ============ Validation Settings ============

        // How often to validate idle connections
        dataSource.setValidationTimeout(5000); // 5 seconds

        // Timeout for connection.isValid() check
        dataSource.setKeepaliveTime(30000); // 30 seconds

        // ============ Performance Settings ============

        // Pool name (for logging and JMX)
        dataSource.setPoolName("MyHikariPool");

        // Enable JMX for monitoring
        dataSource.setRegisterMbeans(true);

        // Connection test query (optional for modern JDBC4 drivers)
        // dataSource.setConnectionTestQuery("SELECT 1");

        System.out.println("[CONFIG] HikariCP DataSource configured:");
        System.out.println("  - Pool Name: " + dataSource.getPoolName());
        System.out.println("  - Min Idle: " + dataSource.getMinimumIdle());
        System.out.println("  - Max Pool Size: " + dataSource.getMaximumPoolSize());
        System.out.println("  - Connection Timeout: " + dataSource.getConnectionTimeout() + "ms");
        System.out.println("  - Idle Timeout: " + dataSource.getIdleTimeout() + "ms");

        return dataSource;
    }
}
