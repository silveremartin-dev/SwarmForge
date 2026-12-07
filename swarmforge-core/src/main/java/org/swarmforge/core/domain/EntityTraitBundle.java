/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.domain.traits.ChcProfileTrait;
import org.swarmforge.core.domain.traits.ChemicalDefenseTrait;
import org.swarmforge.core.domain.traits.CircadianClockTrait;
import org.swarmforge.core.domain.traits.PathIntegrationTrait;
import org.swarmforge.core.domain.traits.SocialCropTrait;
import org.swarmforge.core.domain.traits.TandemRunningTrait;

/**
 * Sparse lazy container for optional high-level biological traits (CHC profile, social crop,
 * tandem running, path integration, chemical defense, circadian clock) attached by {@code entityId}
 * in {@link Colony}. Allocated only on demand (0 bytes per entity by default).
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class EntityTraitBundle {

    private ChcProfileTrait chcTrait;
    private SocialCropTrait socialCropTrait;
    private TandemRunningTrait tandemTrait;
    private PathIntegrationTrait pathIntegrationTrait;
    private ChemicalDefenseTrait chemicalDefenseTrait;
    private CircadianClockTrait circadianTrait;

    public ChcProfileTrait getChcTrait() { return chcTrait != null ? chcTrait : (chcTrait = new ChcProfileTrait()); }
    public SocialCropTrait getSocialCropTrait() { return socialCropTrait != null ? socialCropTrait : (socialCropTrait = new SocialCropTrait()); }
    public TandemRunningTrait getTandemTrait() { return tandemTrait != null ? tandemTrait : (tandemTrait = new TandemRunningTrait()); }
    public PathIntegrationTrait getPathIntegrationTrait() { return pathIntegrationTrait != null ? pathIntegrationTrait : (pathIntegrationTrait = new PathIntegrationTrait()); }
    public ChemicalDefenseTrait getChemicalDefenseTrait() { return chemicalDefenseTrait != null ? chemicalDefenseTrait : (chemicalDefenseTrait = new ChemicalDefenseTrait()); }
    public CircadianClockTrait getCircadianTrait() { return circadianTrait != null ? circadianTrait : (circadianTrait = new CircadianClockTrait()); }
    public boolean hasChemicalDefenseTrait() { return chemicalDefenseTrait != null; }
    public boolean hasCircadianTrait() { return circadianTrait != null; }
}
