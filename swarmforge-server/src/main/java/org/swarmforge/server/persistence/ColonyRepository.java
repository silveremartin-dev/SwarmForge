/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.persistence;

import org.swarmforge.core.domain.Colony;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Repository for persisting {@link Colony} state to the active database backend.
 *
 * <p>Supports two SQL dialects transparently:
 * <ul>
 *   <li><b>PostgreSQL</b> – uses native {@code INSERT ... ON CONFLICT (id) DO UPDATE SET ... EXCLUDED.*} upsert.</li>
 *   <li><b>H2</b> (in-memory offline fallback) – uses standard SQL {@code MERGE INTO} because H2 does not
 *       implement the {@code EXCLUDED} pseudo-table extension even in {@code MODE=PostgreSQL}.</li>
 * </ul>
 *
 * <p>The dialect is detected once at construction time via {@link DatabaseMetaData#getDatabaseProductName()}.
 */
public class ColonyRepository {

    private static final Logger LOG = LoggerFactory.getLogger(ColonyRepository.class);

    private final javax.sql.DataSource dataSource;
    private final ServerCheckpointSerializer serializer = new ServerCheckpointSerializer();
    /** {@code true} when the active connection targets H2 rather than PostgreSQL. */
    private final boolean isH2;

    // ---------------------------------------------------------------------------
    // PostgreSQL upsert  (INSERT … ON CONFLICT; preserves existing wins)
    // ---------------------------------------------------------------------------
    private static final String SQL_UPSERT_PG =
            "INSERT INTO colonies (id, owner_id, name, biomass, age, data) " +
            "VALUES (?, ?, ?, ?, ?, ?) " +
            "ON CONFLICT (id) DO UPDATE SET " +
            "  owner_id = EXCLUDED.owner_id, " +
            "  name     = EXCLUDED.name, " +
            "  biomass  = EXCLUDED.biomass, " +
            "  age      = EXCLUDED.age, " +
            "  data     = EXCLUDED.data";

    // ---------------------------------------------------------------------------
    // H2 upsert  (MERGE INTO … KEY (id); preserves existing wins)
    // ---------------------------------------------------------------------------
    private static final String SQL_UPSERT_H2 =
            "MERGE INTO colonies (id, owner_id, name, biomass, age, data) " +
            "KEY (id) " +
            "VALUES (?, ?, ?, ?, ?, ?)";

    public ColonyRepository(javax.sql.DataSource dataSource) {
        this.dataSource = dataSource;
        this.isH2 = detectH2(dataSource);
        initTable();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Detects whether the underlying JDBC DataSource targets an H2 database.
     *
     * @param ds active JDBC DataSource (may be {@code null})
     * @return {@code true} if H2, {@code false} for PostgreSQL or unknown
     */
    private static boolean detectH2(javax.sql.DataSource ds) {
        if (ds == null) return false;
        try (Connection conn = ds.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String product = meta.getDatabaseProductName();
            return product != null && product.toUpperCase().contains("H2");
        } catch (SQLException e) {
            LOG.warn("Could not detect database dialect, defaulting to PostgreSQL syntax: {}", e.getMessage());
            return false;
        }
    }

    private void initTable() {
        if (dataSource == null)
            return;
        try (Connection conn = dataSource.getConnection();
             var stmt = conn.createStatement()) {
            stmt.execute("""
                        CREATE TABLE IF NOT EXISTS colonies (
                            id VARCHAR(36) PRIMARY KEY,
                            owner_id VARCHAR(255),
                            name VARCHAR(255),
                            biomass FLOAT,
                            age INT,
                            wins INT DEFAULT 0,
                            data BYTEA
                        );
                    """);
        } catch (SQLException e) {
            LOG.error("Failed to initialize colonies table: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Public API
    // ------------------------------------------------------------------

    /**
     * Persists or updates a colony record using a dialect-aware upsert.
     *
     * @param colony  the colony whose state is to be persisted
     * @param ownerId identifier of the player / session owning this colony
     */
    public void save(Colony colony, String ownerId) {
        if (dataSource == null)
            return;

        String sql = isH2 ? SQL_UPSERT_H2 : SQL_UPSERT_PG;
        LOG.debug("Using {} upsert dialect for colony {}", isH2 ? "H2" : "PostgreSQL", colony.getId());

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, colony.getId().toString());
            ps.setString(2, ownerId);
            ps.setString(3, "Colony " + colony.getId().toString().substring(0, 8));
            ps.setFloat(4, colony.getTotalBiomass());
            ps.setInt(5, colony.getAgeInTicks());

            // Serialize colony state to a versioned JSON DTO payload
            ps.setBytes(6, serializer.serializeColony(colony));

            ps.executeUpdate();
            LOG.info("Saved colony: {}", colony.getId());
        } catch (SQLException | IOException e) {
            LOG.error("Failed to save colony {}: {}", colony.getId(), e.getMessage(), e);
        }
    }

    /**
     * Loads and deserializes a colony by its UUID string.
     *
     * @param colonyId UUID string of the target colony
     * @return the deserialized {@link Colony}, or {@code null} if not found or on error
     */
    public Colony load(String colonyId) {
        if (dataSource == null)
            return null;

        String sql = "SELECT data FROM colonies WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, colonyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    byte[] data = rs.getBytes("data");
                    if (data == null || data.length == 0) return null;
                    return serializer.deserializeColony(data);
                }
            }
        } catch (SQLException | IOException e) {
            LOG.error("Failed to load colony {}: {}", colonyId, e.getMessage(), e);
        }
        return null;
    }
}

