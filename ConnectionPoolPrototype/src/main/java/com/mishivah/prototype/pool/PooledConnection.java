package com.mishivah.prototype.pool;

import java.sql.Connection;

/**
 * Wrapper around a physical database connection that tracks metadata.
 *
 * This class holds:
 * 1. The actual JDBC Connection object
 * 2. Metadata for pool management (creation time, last used, etc.)
 * 3. Statistics for this specific connection
 */
public class PooledConnection {

    private final Connection physicalConnection;
    private final int connectionId;
    private final long createdTime;
    private long lastUsedTime;
    private int borrowCount;
    private boolean currentlyBorrowed;

    public PooledConnection(Connection physicalConnection, int connectionId, long createdTime) {
        this.physicalConnection = physicalConnection;
        this.connectionId = connectionId;
        this.createdTime = createdTime;
        this.lastUsedTime = createdTime;
        this.borrowCount = 0;
        this.currentlyBorrowed = false;
    }

    public Connection getPhysicalConnection() {
        return physicalConnection;
    }

    public int getConnectionId() {
        return connectionId;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public long getLastUsedTime() {
        return lastUsedTime;
    }

    public int getBorrowCount() {
        return borrowCount;
    }

    public boolean isCurrentlyBorrowed() {
        return currentlyBorrowed;
    }

    /**
     * Called when connection is borrowed from pool.
     */
    public void markBorrowed() {
        this.currentlyBorrowed = true;
        this.lastUsedTime = System.currentTimeMillis();
        this.borrowCount++;
    }

    /**
     * Called when connection is returned to pool.
     */
    public void markReturned() {
        this.currentlyBorrowed = false;
        this.lastUsedTime = System.currentTimeMillis();
    }

    /**
     * Get age of this connection in milliseconds.
     */
    public long getAgeMs() {
        return System.currentTimeMillis() - createdTime;
    }

    /**
     * Get idle time in milliseconds.
     */
    public long getIdleTimeMs() {
        return currentlyBorrowed ? 0 : System.currentTimeMillis() - lastUsedTime;
    }

    @Override
    public String toString() {
        return String.format("PooledConnection{id=%d, borrowed=%s, borrowCount=%d, ageMs=%d}",
                connectionId, currentlyBorrowed, borrowCount, getAgeMs());
    }
}
