package com.mishivah.prototype.spring.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;

/**
 * DataSource configuration for SQL Server (running in Finch container).
 *
 * Activate with: -Dspring.profiles.active=sqlserver
 */
@Configuration
@Profile("sqlserver")
public class SqlServerDataSourceConfig {

    @Bean
    @Primary
    public DataSource sqlServerDataSource() {
        HikariDataSource dataSource = new HikariDataSource();

        // SQL Server connection settings
        dataSource.setJdbcUrl("jdbc:sqlserver://localhost:1433;databaseName=testdb;encrypt=false;trustServerCertificate=true");
        dataSource.setUsername("sa");
        dataSource.setPassword("YourStrong@Password123");
        dataSource.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");

        // Pool settings
        dataSource.setMinimumIdle(2);
        dataSource.setMaximumPoolSize(10);
        dataSource.setConnectionTimeout(30000);
        dataSource.setIdleTimeout(600000);
        dataSource.setMaxLifetime(1800000);

        // SQL Server specific
        dataSource.setConnectionTestQuery("SELECT 1");
        dataSource.setPoolName("SQLServerHikariPool");
        dataSource.setRegisterMbeans(true);

        System.out.println("[CONFIG] SQL Server DataSource configured:");
        System.out.println("  - URL: " + dataSource.getJdbcUrl());
        System.out.println("  - Pool Name: " + dataSource.getPoolName());
        System.out.println("  - Max Pool Size: " + dataSource.getMaximumPoolSize());

        return dataSource;
    }
}
