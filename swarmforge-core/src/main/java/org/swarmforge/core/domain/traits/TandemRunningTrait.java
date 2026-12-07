/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain.traits;
import org.swarmforge.core.domain.TandemRole;

import java.io.Serializable;
import java.util.UUID;
import org.swarmforge.core.domain.EntityRef;

/**
 * Tandem Running Trait for recruitment dynamics in Formicidae (e.g. Temnothorax albipennis).
 * Models bidirectional tactile feedback loops between leaders and followers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class TandemRunningTrait implements Serializable {
    private static final long serialVersionUID = 1L;

    private TandemRole role = TandemRole.NONE;
    private UUID partnerId = null;
    private long lastContactTick = 0;

    public TandemRole getRole() {
        return role;
    }

    public void setRole(TandemRole role) {
        this.role = (role != null) ? role : TandemRole.NONE;
    }

    public UUID getPartnerId() {
        return partnerId;
    }

    public void setPartnerId(UUID partnerId) {
        this.partnerId = partnerId;
    }

    public long getLastContactTick() {
        return lastContactTick;
    }

    public void setLastContactTick(long tick) {
        this.lastContactTick = tick;
    }

    public boolean isLeader() {
        return role == TandemRole.LEADER;
    }

    public boolean isFollower() {
        return role == TandemRole.FOLLOWER;
    }

    public void pair(UUID selfId, EntityRef partner, boolean asLeader) {
        if (partner == null) return;
        this.role = asLeader ? TandemRole.LEADER : TandemRole.FOLLOWER;
        this.partnerId = partner.getId();
        this.lastContactTick = 0;
    }

    public void reset() {
        this.role = TandemRole.NONE;
        this.partnerId = null;
        this.lastContactTick = 0;
    }
}
