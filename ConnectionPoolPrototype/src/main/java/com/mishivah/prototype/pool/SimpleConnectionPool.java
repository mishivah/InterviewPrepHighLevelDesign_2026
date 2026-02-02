package com.mishivah.prototype.pool;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A simple connection pool implementation to demonstrate core concepts.
 *
 * This is for EDUCATIONAL purposes only. In production, use HikariCP, Apache DBCP2, or C3P0.
 *
 * Key Concepts Demonstrated:
 * 1. Pre-creating connections (avoiding connection creation overhead per request)
 * 2. Reusing connections (borrow and return mechanism)
 * 3. Thread-safe access using BlockingQueue
 * 4. Connection validation before use
 * 5. Maximum pool size limiting
 */
public class SimpleConnectionPool {

    // Configuration
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final int maxPoolSize;
    private final int minPoolSize;
    private final long connectionTimeoutMs;
    private final long maxIdleTimeMs;

    // Pool state
    private final BlockingQueue<PooledConnection> availableConnections;
    private final AtomicInteger totalConnectionsCreated;
    private final AtomicInteger activeConnections;
    private volatile boolean isShutdown;

    // Statistics for monitoring
    private final AtomicInteger totalBorrows;
    private final AtomicInteger totalReturns;
    private final AtomicInteger connectionWaits;

    public SimpleConnectionPool(String jdbcUrl, String username, String password,
                                 int minPoolSize, int maxPoolSize,
                                 long connectionTimeoutMs, long maxIdleTimeMs) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        this.minPoolSize = minPoolSize;
        this.maxPoolSize = maxPoolSize;
        this.connectionTimeoutMs = connectionTimeoutMs;
        this.maxIdleTimeMs = maxIdleTimeMs;

        // BlockingQueue ensures thread-safe access without explicit synchronization
        this.availableConnections = new ArrayBlockingQueue<>(maxPoolSize);
        this.totalConnectionsCreated = new AtomicInteger(0);
        this.activeConnections = new AtomicInteger(0);
        this.isShutdown = false;

        // Statistics
        this.totalBorrows = new AtomicInteger(0);
        this.totalReturns = new AtomicInteger(0);
        this.connectionWaits = new AtomicInteger(0);

        // Initialize minimum connections at startup
        initializePool();
    }

    /**
     * Initialize the pool with minimum connections.
     * This is called at startup to "warm up" the pool.
     */
    private void initializePool() {
        System.out.println("[POOL] Initializing connection pool...");
        System.out.println("[POOL] Creating " + minPoolSize + " initial connections");

        for (int i = 0; i < minPoolSize; i++) {
            try {
                PooledConnection conn = createNewConnection();
                availableConnections.offer(conn);
                System.out.println("[POOL] Created initial connection #" + (i + 1));
            } catch (SQLException e) {
                System.err.println("[POOL] Failed to create initial connection: " + e.getMessage());
            }
        }

        System.out.println("[POOL] Pool initialized with " + availableConnections.size() + " connections");
    }

    /**
     * Creates a new physical database connection.
     * This is expensive - involves network round trip, authentication, etc.
     */
    private PooledConnection createNewConnection() throws SQLException {
        long startTime = System.currentTimeMillis();

        // Simulate the overhead of creating a real connection
        // In reality, this involves:
        // 1. TCP handshake
        // 2. SSL/TLS negotiation (if using secure connection)
        // 3. Database authentication
        // 4. Session initialization
        Connection physicalConnection = DriverManager.getConnection(jdbcUrl, username, password);

        long creationTime = System.currentTimeMillis() - startTime;
        int connNumber = totalConnectionsCreated.incrementAndGet();

        System.out.println("[POOL] New connection #" + connNumber + " created in " + creationTime + "ms");

        return new PooledConnection(physicalConnection, connNumber, System.currentTimeMillis());
    }

    /**
     * BORROW a connection from the pool.
     *
     * This is what applications call when they need a database connection.
     * The connection is "checked out" and must be returned when done.
     */
    public Connection borrowConnection() throws SQLException {
        if (isShutdown) {
            throw new SQLException("Connection pool is shut down");
        }

        totalBorrows.incrementAndGet();
        long startWaitTime = System.currentTimeMillis();

        // Try to get an existing connection from the pool
        PooledConnection pooledConn = availableConnections.poll();

        if (pooledConn != null) {
            // Great! We got a connection without waiting
            if (isConnectionValid(pooledConn)) {
                activeConnections.incrementAndGet();
                pooledConn.markBorrowed();
                System.out.println("[BORROW] Thread " + Thread.currentThread().getName() +
                                   " got connection #" + pooledConn.getConnectionId() + " (instant)");
                return new ConnectionWrapper(pooledConn, this);
            } else {
                // Connection is stale, close it and try again
                System.out.println("[POOL] Connection #" + pooledConn.getConnectionId() + " was stale, closing");
                closePhysicalConnection(pooledConn);
                return borrowConnection(); // Recursive call to get another
            }
        }

        // No connection available, check if we can create a new one
        if (totalConnectionsCreated.get() < maxPoolSize) {
            try {
                PooledConnection newConn = createNewConnection();
                activeConnections.incrementAndGet();
                newConn.markBorrowed();
                System.out.println("[BORROW] Thread " + Thread.currentThread().getName() +
                                   " got NEW connection #" + newConn.getConnectionId());
                return new ConnectionWrapper(newConn, this);
            } catch (SQLException e) {
                System.err.println("[POOL] Failed to create new connection: " + e.getMessage());
            }
        }

        // Pool is at max capacity, must wait for a connection to be returned
        connectionWaits.incrementAndGet();
        System.out.println("[WAIT] Thread " + Thread.currentThread().getName() +
                           " waiting for connection (pool full at " + maxPoolSize + ")");

        try {
            pooledConn = availableConnections.poll(connectionTimeoutMs, TimeUnit.MILLISECONDS);

            if (pooledConn == null) {
                long waitTime = System.currentTimeMillis() - startWaitTime;
                throw new SQLException("Connection timeout after " + waitTime +
                                      "ms. Pool exhausted (max=" + maxPoolSize + ")");
            }

            long waitTime = System.currentTimeMillis() - startWaitTime;

            if (isConnectionValid(pooledConn)) {
                activeConnections.incrementAndGet();
                pooledConn.markBorrowed();
                System.out.println("[BORROW] Thread " + Thread.currentThread().getName() +
                                   " got connection #" + pooledConn.getConnectionId() +
                                   " after waiting " + waitTime + "ms");
                return new ConnectionWrapper(pooledConn, this);
            } else {
                closePhysicalConnection(pooledConn);
                return borrowConnection();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrupted while waiting for connection", e);
        }
    }

    /**
     * RETURN a connection to the pool.
     *
     * This is called when the application is done using the connection.
     * The connection is "checked in" and becomes available for reuse.
     */
    void returnConnection(PooledConnection pooledConn) {
        if (pooledConn == null) return;

        totalReturns.incrementAndGet();
        activeConnections.decrementAndGet();
        pooledConn.markReturned();

        if (isShutdown || !isConnectionValid(pooledConn)) {
            closePhysicalConnection(pooledConn);
            System.out.println("[RETURN] Connection #" + pooledConn.getConnectionId() + " closed (invalid/shutdown)");
            return;
        }

        // Reset connection state before returning to pool
        try {
            resetConnectionState(pooledConn.getPhysicalConnection());
        } catch (SQLException e) {
            closePhysicalConnection(pooledConn);
            System.out.println("[RETURN] Connection #" + pooledConn.getConnectionId() + " closed (reset failed)");
            return;
        }

        // Return to pool for reuse
        boolean offered = availableConnections.offer(pooledConn);
        if (offered) {
            System.out.println("[RETURN] Thread " + Thread.currentThread().getName() +
                               " returned connection #" + pooledConn.getConnectionId() + " to pool");
        } else {
            // Pool is full (shouldn't happen normally)
            closePhysicalConnection(pooledConn);
            System.out.println("[RETURN] Connection #" + pooledConn.getConnectionId() + " closed (pool full)");
        }
    }

    /**
     * Validates that a connection is still usable.
     */
    private boolean isConnectionValid(PooledConnection pooledConn) {
        try {
            // Check if connection has been idle too long
            if (System.currentTimeMillis() - pooledConn.getLastUsedTime() > maxIdleTimeMs) {
                return false;
            }

            // Check if physical connection is still valid
            Connection conn = pooledConn.getPhysicalConnection();
            return conn != null && !conn.isClosed() && conn.isValid(1);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Reset connection state before returning to pool.
     * This ensures the next borrower gets a "clean" connection.
     */
    private void resetConnectionState(Connection conn) throws SQLException {
        if (!conn.getAutoCommit()) {
            conn.rollback();
            conn.setAutoCommit(true);
        }
        conn.clearWarnings();
    }

    /**
     * Close the physical database connection.
     */
    private void closePhysicalConnection(PooledConnection pooledConn) {
        try {
            Connection conn = pooledConn.getPhysicalConnection();
            if (conn != null && !conn.isClosed()) {
                conn.close();
            }
        } catch (SQLException e) {
            // Ignore close errors
        }
    }

    /**
     * Shutdown the connection pool and release all resources.
     */
    public void shutdown() {
        System.out.println("[POOL] Shutting down connection pool...");
        isShutdown = true;

        PooledConnection conn;
        while ((conn = availableConnections.poll()) != null) {
            closePhysicalConnection(conn);
        }

        System.out.println("[POOL] Pool shutdown complete");
    }

    /**
     * Get pool statistics for monitoring.
     */
    public PoolStats getStats() {
        return new PoolStats(
            availableConnections.size(),
            activeConnections.get(),
            totalConnectionsCreated.get(),
            maxPoolSize,
            totalBorrows.get(),
            totalReturns.get(),
            connectionWaits.get()
        );
    }

    /**
     * Statistics class for pool monitoring.
     */
    public record PoolStats(
        int availableConnections,
        int activeConnections,
        int totalCreated,
        int maxPoolSize,
        int totalBorrows,
        int totalReturns,
        int connectionWaits
    ) {
        @Override
        public String toString() {
            return String.format("""
                ====== Connection Pool Stats ======
                Available Connections: %d
                Active Connections:    %d
                Total Created:         %d
                Max Pool Size:         %d
                Total Borrows:         %d
                Total Returns:         %d
                Connection Waits:      %d
                ===================================
                """, availableConnections, activeConnections, totalCreated,
                maxPoolSize, totalBorrows, totalReturns, connectionWaits);
        }
    }
}
