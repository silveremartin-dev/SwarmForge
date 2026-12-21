/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.persistence;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Pooled database connection manager backed by HikariCP for PostgreSQL with automatic H2 In-Memory fallback.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class DatabaseManager {

    private static final Logger LOG = LoggerFactory.getLogger(DatabaseManager.class);

    private final String pgJdbcUrl;
    private final String username;
    private final String password;
    private HikariDataSource dataSource;
    private Connection connection;
    private boolean h2Fallback = false;

    public DatabaseManager(String host, int port, String database, String username, String password) {
        this.pgJdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database;
        this.username = username;
        this.password = password;
    }

    /**
     * Connect to the database using a HikariCP pool. Attempts PostgreSQL first; if unreachable, falls back to H2 in-memory.
     */
    public synchronized void connect() throws SQLException {
        try {
            HikariConfig pgCfg = new HikariConfig();
            pgCfg.setJdbcUrl(pgJdbcUrl);
            pgCfg.setUsername(username);
            pgCfg.setPassword(password);
            pgCfg.setConnectionTimeout(2000);
            pgCfg.setMaximumPoolSize(10);
            pgCfg.setMinimumIdle(2);
            pgCfg.setPoolName("SwarmForge-PG");
            this.dataSource = new HikariDataSource(pgCfg);
            try (Connection probe = dataSource.getConnection()) {
                this.h2Fallback = false;
            }
            LOG.info("Connected to PostgreSQL via HikariCP: {}", pgJdbcUrl);
        } catch (Exception e) {
            if (dataSource != null) {
                dataSource.close();
                dataSource = null;
            }
            LOG.warn("PostgreSQL unreachable ({}). Falling back to H2 In-Memory HikariCP pool...", e.getMessage());
            connectH2InMemory();
        }
        initSchema();
    }

    private void connectH2InMemory() throws SQLException {
        HikariConfig h2Cfg = new HikariConfig();
        h2Cfg.setDriverClassName("org.h2.Driver");
        h2Cfg.setJdbcUrl("jdbc:h2:mem:swarmforge_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE");
        h2Cfg.setUsername("sa");
        h2Cfg.setPassword("");
        h2Cfg.setMaximumPoolSize(8);
        h2Cfg.setPoolName("SwarmForge-H2");
        this.dataSource = new HikariDataSource(h2Cfg);
        try (Connection probe = dataSource.getConnection()) {
            this.h2Fallback = true;
        }
        LOG.info("Connected to H2 In-Memory Database via HikariCP (Offline / Standalone Mode)");
    }

    /**
     * Initializes core database tables if they do not exist.
     */
    private void initSchema() {
        if (dataSource == null) return;
        String ddl = """
            CREATE TABLE IF NOT EXISTS worlds (
                id UUID PRIMARY KEY,
                name VARCHAR(255) NOT NULL,
                width INT NOT NULL,
                height INT NOT NULL,
                depth INT NOT NULL,
                latitude DOUBLE PRECISION,
                longitude DOUBLE PRECISION,
                altitude DOUBLE PRECISION,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            
            CREATE TABLE IF NOT EXISTS colonies (
                id VARCHAR(36) PRIMARY KEY,
                owner_id VARCHAR(255),
                name VARCHAR(255),
                biomass FLOAT,
                age INT,
                wins INT DEFAULT 0,
                data BYTEA,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            
            CREATE TABLE IF NOT EXISTS checkpoints (
                id UUID PRIMARY KEY,
                world_id UUID REFERENCES worlds(id) ON DELETE CASCADE,
                tick BIGINT NOT NULL,
                name VARCHAR(255),
                cells_data BYTEA,
                colonies_data BYTEA,
                individuals_data BYTEA,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            """;
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(ddl);
            LOG.debug("Database schema initialized successfully.");
        } catch (SQLException e) {
            LOG.warn("Error initializing database schema: {}", e.getMessage());
        }
    }

    /** Returns the pooled DataSource for concurrent multi-threaded JDBC access. */
    public HikariDataSource getDataSource() {
        return dataSource;
    }

    /** Borrows a fresh pooled connection from HikariCP (caller must close it). */
    public Connection openConnection() throws SQLException {
        return dataSource != null ? dataSource.getConnection() : connection;
    }

    /**
     * Get the active connection.
     */
    public Connection getConnection() {
        return connection;
    }

    /**
     * Close the connection and shut down the HikariCP pool.
     */
    public synchronized void disconnect() {
        cachedColonyRepo = null;
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                LOG.warn("Error closing connection: {}", e.getMessage());
            }
            connection = null;
        }
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
            LOG.info("Disconnected from database pool ({})", (h2Fallback ? "H2" : "PostgreSQL"));
        }
    }

    /**
     * Check if database is connected.
     */
    public boolean isConnected() {
        return dataSource != null && !dataSource.isClosed();
    }

    public boolean isH2Fallback() {
        return h2Fallback;
    }

    /**
     * Create repository instances backed by the HikariCP connection pool.
     */
    public WorldRepository worldRepository() {
        return new WorldRepository(dataSource);
    }

    public CheckpointRepository checkpointRepository() {
        return new CheckpointRepository(dataSource);
    }

    private ColonyRepository cachedColonyRepo;

    public synchronized ColonyRepository colonyRepository() {
        if (cachedColonyRepo == null && dataSource != null) {
            cachedColonyRepo = new ColonyRepository(dataSource);
        }
        return cachedColonyRepo;
    }
}
