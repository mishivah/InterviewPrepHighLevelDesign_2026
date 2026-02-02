package com.mishivah.prototype.spring.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;

/**
 * DataSource configuration for PostgreSQL (running in Finch container).
 *
 * Activate with: -Dspring.profiles.active=postgres
 */
@Configuration
@Profile("postgres")
public class PostgresDataSourceConfig {

    @Bean
    @Primary
    public DataSource postgresDataSource() {
        HikariDataSource dataSource = new HikariDataSource();

        // PostgreSQL connection settings
        dataSource.setJdbcUrl("jdbc:postgresql://localhost:5432/testdb");
        dataSource.setUsername("postgres");
        dataSource.setPassword("postgres123");
        dataSource.setDriverClassName("org.postgresql.Driver");

        // Pool settings
        dataSource.setMinimumIdle(2);
        dataSource.setMaximumPoolSize(10);
        dataSource.setConnectionTimeout(30000);
        dataSource.setIdleTimeout(600000);
        dataSource.setMaxLifetime(1800000);

        dataSource.setPoolName("PostgresHikariPool");
        dataSource.setRegisterMbeans(true);

        System.out.println("[CONFIG] PostgreSQL DataSource configured:");
        System.out.println("  - URL: " + dataSource.getJdbcUrl());
        System.out.println("  - Pool Name: " + dataSource.getPoolName());
        System.out.println("  - Max Pool Size: " + dataSource.getMaximumPoolSize());

        return dataSource;
    }
}
