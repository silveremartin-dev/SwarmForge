/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.behavior.AgentView;
import org.swarmforge.core.behavior.ReasoningArchitecture;
import org.swarmforge.core.behavior.ReasoningArchitecture.Action;
import org.swarmforge.core.behavior.ReasoningArchitecture.ActionResult;
import org.swarmforge.core.domain.traits.*;
import org.swarmforge.core.engine.CompactDodEntityBuffer;
import org.swarmforge.core.engine.DodCognitiveStateBuffer;
import org.swarmforge.core.engine.DodEntityMetadataBuffer;
import org.swarmforge.core.genetics.Genome;
import org.swarmforge.core.genetics.HaplodiploidGenome;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.structure.ConstructionManager;
import org.swarmforge.core.util.SimulationTimeConverter;
import org.swarmforge.core.world.VegetationSystem;
import org.swarmforge.core.world.WeatherSystem;

import java.util.Collections;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Zero-state immutable Data-Oriented Design (DOD) entity handle referencing an insect solely by its
 * owning {@link Colony} and stable {@code entityId} within the colony's contiguous SoA buffers.
 *
 * <p>Contains zero mutable fields; all kinematic, physiological, cognitive, and genetic state
 * resides exclusively in {@link CompactDodEntityBuffer}, {@link DodCognitiveStateBuffer}, and
 * {@link DodEntityMetadataBuffer}.
 *
 * @param colony   owning colony holding the SoA buffers
 * @param entityId stable external entity identifier resolved to a dense slot in O(1)
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public record EntityRef(Colony colony, int entityId) implements AgentView {

    /** Resolves this handle's current dense SoA array slot in O(1), or {@code -1} if despawned. */
    public int slot() {
        if (colony == null || entityId < 0) return -1;
        CompactDodEntityBuffer dod = colony.getDodBuffer();
        return dod != null ? dod.resolveSlot(entityId) : -1;
    }

    private CompactDodEntityBuffer dod() { return colony.getDodBuffer(); }
    private DodCognitiveStateBuffer cog() { return colony.getCognitiveBuffer(); }
    private DodEntityMetadataBuffer meta() { return colony.getMetadataBuffer(); }

    public static void resetEntityNumberGenerator() { DodEntityMetadataBuffer.resetEntityNumberGenerator(); }
    public static void setNextEntityNumber(long nextVal) { DodEntityMetadataBuffer.setNextEntityNumber(nextVal); }

    public long getIndividualNumber() { int s = slot(); return s >= 0 ? meta().entityNumber[s] : 0L; }
    public String getFormattedId() { int s = slot(); return s >= 0 ? meta().getFormattedId(s) : "insect_0"; }
    public UUID getId() { int s = slot(); return s >= 0 ? meta().getUuid(s) : new UUID(0L, 0L); }
    @Override public String getAgentId() { return getId().toString(); }
    @Override public UUID getColonyId() { return colony != null ? colony.getId() : null; }

    @Override public float getX() { int s = slot(); return s >= 0 ? dod().posX[s] : 0f; }
    @Override public float getY() { int s = slot(); return s >= 0 ? dod().posY[s] : 0f; }
    @Override public float getZ() { int s = slot(); return s >= 0 ? dod().posZ[s] : 0f; }
    @Override public float getHeading() { int s = slot(); return s >= 0 ? dod().heading[s] : 0f; }
    public void setX(float x) { int s = slot(); if (s >= 0) dod().posX[s] = x; }
    public void setY(float y) { int s = slot(); if (s >= 0) dod().posY[s] = y; }
    public void setZ(float z) { int s = slot(); if (s >= 0) dod().posZ[s] = z; }
    public void setPosition(float x, float y, float z) {
        int s = slot();
        if (s >= 0) { CompactDodEntityBuffer d = dod(); d.posX[s] = x; d.posY[s] = y; d.posZ[s] = z; }
    }
    public void setHeading(float heading) { int s = slot(); if (s >= 0) dod().heading[s] = heading; }

    @Override public float getHomeX() { int s = slot(); return s >= 0 ? cog().homeX[s] : 0f; }
    @Override public float getHomeY() { int s = slot(); return s >= 0 ? cog().homeY[s] : 0f; }
    @Override public float getHomeZ() { int s = slot(); return s >= 0 ? cog().homeZ[s] : 0f; }
    public void setHomePosition(float x, float y, float z) {
        int s = slot();
        if (s >= 0) { DodCognitiveStateBuffer c = cog(); c.homeX[s] = x; c.homeY[s] = y; c.homeZ[s] = z; }
    }

    public boolean isAlive() { int s = slot(); return s >= 0 && dod().alive[s] != 0; }
    public float getHealth() { int s = slot(); return s >= 0 ? dod().health[s] : 0f; }
    public void setHealth(float h) {
        int s = slot();
        if (s >= 0) {
            float clamped = Math.max(0f, Math.min(meta().maxHealth[s], h));
            dod().health[s] = clamped;
            if (clamped <= 0f) die("Health Depleted");
        }
    }
    public float getMaxHealth() { int s = slot(); return s >= 0 ? meta().maxHealth[s] : 100f; }
    public void setMaxHealth(float mh) { int s = slot(); if (s >= 0) meta().maxHealth[s] = mh; }

    public float getEnergy() { int s = slot(); return s >= 0 ? dod().energy[s] : 0f; }
    @Override public float getEnergyLevel() { float maxE = getMaxEnergy(); return maxE > 0f ? Math.max(0f, Math.min(1f, getEnergy() / maxE)) : 0f; }
    public float getMaxEnergy() { int s = slot(); return s >= 0 ? meta().maxEnergy[s] : 100f; }
    public void setEnergy(float e) { int s = slot(); if (s >= 0) dod().energy[s] = Math.max(0f, Math.min(meta().maxEnergy[s], e)); }
    public void addEnergy(float amt) { setEnergy(getEnergy() + amt); }
    public void restoreEnergy(float amt) { addEnergy(amt); }
    public void consumeEnergy(float amt) { setEnergy(getEnergy() - amt); }

    @Override public float getHunger() { int s = slot(); return s >= 0 ? cog().hunger[s] : 0f; }
    public void setHunger(float h) { int s = slot(); if (s >= 0) cog().hunger[s] = Math.max(0f, Math.min(100f, h)); }
    public float getThirst() { int s = slot(); return s >= 0 ? cog().thirst[s] : 0f; }
    public void setThirst(float t) { int s = slot(); if (s >= 0) cog().thirst[s] = Math.max(0f, Math.min(100f, t)); }
    public void hydrate(float amt) { setThirst(getThirst() - amt); }
    public void feed(float amt) { setHunger(getHunger() - amt); addEnergy(amt * 0.5f); }
    public float getFatigue() { int s = slot(); return s >= 0 ? meta().fatigue[s] : 0f; }
    public void setFatigue(float f) { int s = slot(); if (s >= 0) meta().fatigue[s] = Math.max(0f, f); }

    public float getAgeInSeconds() { int s = slot(); return s >= 0 ? cog().ageInSeconds[s] : 0f; }
    public void setAgeInSeconds(float sec) { int s = slot(); if (s >= 0) cog().ageInSeconds[s] = Math.max(0f, sec); }
    public int getAge() { return (int) getAgeInSeconds(); }
    public void setAge(int ageSec) { setAgeInSeconds(ageSec); }

    public Caste getCaste() { int s = slot(); return s >= 0 ? Caste.fromOrdinal(dod().caste[s]) : Caste.WORKER; }
    public void setCaste(Caste c) { int s = slot(); if (s >= 0 && c != null) dod().caste[s] = (byte) c.ordinal(); }
    public Job getJob() { int s = slot(); return s >= 0 ? Job.fromOrdinal(dod().job[s]) : Job.IDLE; }
    public void setJob(Job j) { int s = slot(); if (s >= 0 && j != null) dod().job[s] = (byte) j.ordinal(); }
    public LifeStage getLifeStage() { int s = slot(); return s >= 0 ? LifeStage.fromOrdinal(cog().lifeStage[s]) : LifeStage.ADULT; }
    public void setLifeStage(LifeStage ls) { int s = slot(); if (s >= 0 && ls != null) cog().lifeStage[s] = (byte) ls.ordinal(); }
    public CarriedItem getCarriedItem() { int s = slot(); return s >= 0 ? CarriedItem.fromOrdinal(cog().carriedItem[s]) : CarriedItem.NONE; }
    public void setCarriedItem(CarriedItem item) { int s = slot(); if (s >= 0 && item != null) cog().carriedItem[s] = (byte) item.ordinal(); }
    public ResourceType getCarriedResourceType() { int s = slot(); return s >= 0 ? meta().getCarriedResourceType(s) : null; }
    public void setCarriedResourceType(ResourceType t) { int s = slot(); if (s >= 0) meta().setCarriedResourceType(s, t); }
    public AiState getState() { int s = slot(); return s >= 0 ? AiState.fromOrdinal(meta().aiState[s]) : AiState.IDLE; }
    public void setState(AiState st) { int s = slot(); if (s >= 0 && st != null) meta().aiState[s] = (byte) st.ordinal(); }

    @Override public boolean isCarryingFood() { return getCarriedItem() == CarriedItem.FOOD; }
    @Override public boolean isSoldier() { return getCaste() == Caste.SOLDIER; }
    @Override public boolean isQueen() { return getCaste() == Caste.QUEEN; }
    @Override public boolean isNurse() { return getCaste() == Caste.NURSE || getJob() == Job.NURSE; }
    @Override public boolean isDrone() { return getCaste() == Caste.MALE; }
    @Override public boolean isAtNest() {
        float dx = getX() - getHomeX(), dy = getY() - getHomeY();
        return (dx * dx + dy * dy) < 25.0f;
    }

    @Override public Species getSpecies() { int s = slot(); return s >= 0 ? meta().species[s] : (colony != null ? colony.getSpecies() : null); }
    public void setSpecies(Species sp) { int s = slot(); if (s >= 0) { meta().species[s] = sp; applyBiologicalCasteStats(); } }
    @Override public Set<ResourceType> getForagingTypes() {
        Species sp = getSpecies();
        return sp != null && sp.getForagingTypes() != null ? sp.getForagingTypes() : Collections.emptySet();
    }
    public CasteTemplate getCasteTemplate() { int s = slot(); return s >= 0 ? meta().casteTemplate[s] : null; }
    public void setCasteTemplate(CasteTemplate ct) { int s = slot(); if (s >= 0) { meta().casteTemplate[s] = ct; applyBiologicalCasteStats(); } }
    public ReasoningArchitecture getBrain() { int s = slot(); return s >= 0 ? meta().brain[s] : null; }
    public void setBrain(ReasoningArchitecture b) { int s = slot(); if (s >= 0) meta().brain[s] = b; }
    public Action getCachedAction() { int s = slot(); return s >= 0 ? meta().cachedAction[s] : null; }
    public void setCachedAction(Action a) { int s = slot(); if (s >= 0) meta().cachedAction[s] = a; }
    public long getLastDecisionTick() { int s = slot(); return s >= 0 ? meta().lastDecisionTick[s] : -100L; }
    public void setLastDecisionTick(long tick) { int s = slot(); if (s >= 0) meta().lastDecisionTick[s] = tick; }
    public int getDecisionInterval() { int s = slot(); return s >= 0 ? meta().decisionInterval[s] : 6; }
    public void setDecisionInterval(int iv) { int s = slot(); if (s >= 0) meta().decisionInterval[s] = Math.max(1, iv); }
    public int getDynamicDecisionInterval() {
        AiState st = getState();
        if (getHealth() < getMaxHealth() * 0.5f || st == AiState.ATTACKING || st == AiState.FLEEING) return 1;
        if (st == AiState.RESTING || st == AiState.IDLE) return 20;
        return getDecisionInterval();
    }
    public int getPackedStateFlags() {
        int f = 0;
        if (isAlive()) f |= 1;
        if (getCarriedResourceType() != null) f |= 2;
        if (isClimbingTree()) f |= 4;
        return f;
    }

    public Personality getPersonality() { int s = slot(); return s >= 0 ? meta().personality[s] : null; }
    public void setPersonality(Personality p) { int s = slot(); if (s >= 0) meta().personality[s] = p; }
    public Genome getGenome() {
        int s = slot();
        if (s < 0) return null;
        Genome g = meta().genome[s];
        if (g == null && meta().haplodiploidGenome[s] != null) {
            g = Genome.fromHaplodiploid(meta().haplodiploidGenome[s]);
            meta().genome[s] = g;
        }
        return g;
    }
    public void setGenome(Genome g) { int s = slot(); if (s >= 0) meta().genome[s] = g; }
    public HaplodiploidGenome getHaplodiploidGenome() { int s = slot(); return s >= 0 ? meta().haplodiploidGenome[s] : null; }
    public void setHaplodiploidGenome(HaplodiploidGenome g) { int s = slot(); if (s >= 0) meta().haplodiploidGenome[s] = g; }
    public Random getRandom() { int s = slot(); return s >= 0 && meta().rng[s] != null ? meta().rng[s] : (colony != null ? colony.getRandom() : new Random(1337L)); }
    public void setRandom(Random r) { int s = slot(); if (s >= 0) meta().rng[s] = r; }

    public boolean isClimbingTree() { int s = slot(); return s >= 0 && (meta().flags[s] & DodEntityMetadataBuffer.FLAG_CLIMBING_TREE) != 0; }
    public void setClimbingTree(boolean c) { int s = slot(); if (s >= 0) { if (c) meta().flags[s] |= DodEntityMetadataBuffer.FLAG_CLIMBING_TREE; else meta().flags[s] &= ~DodEntityMetadataBuffer.FLAG_CLIMBING_TREE; } }
    public float getTreeClimbHeight() { int s = slot(); return s >= 0 ? meta().treeClimbHeight[s] : 0f; }
    public void climbTree(float targetHeight) {
        int s = slot();
        if (s >= 0) { setClimbingTree(true); meta().treeClimbHeight[s] = Math.max(0f, targetHeight); setZ(Math.max(getZ(), meta().treeClimbHeight[s])); }
    }
    public void descendTree() {
        int s = slot();
        if (s >= 0) { setClimbingTree(false); setZ(Math.max(0f, getZ() - meta().treeClimbHeight[s])); meta().treeClimbHeight[s] = 0f; }
    }
    @Override public boolean canFly() {
        CasteTemplate ct = getCasteTemplate();
        if (ct != null && (ct.isCanFly() || ct.canFly())) return true;
        Species sp = getSpecies();
        if (sp != null && sp.isWorkersCanFly()) return true;
        Caste c = getCaste();
        return c == Caste.QUEEN || c == Caste.MALE;
    }
    @Override public boolean isFlying() { return canFly() && getZ() > getSurfaceElevation() + 0.5f; }
    public float getSurfaceElevation() { return (colony != null && colony.getTerrarium() != null) ? colony.getTerrarium().getSurfaceElevation(getX(), getY()) : 0f; }
    public float getMaturationThreshold() { int s = slot(); return s >= 0 ? meta().maturationThreshold[s] : 172800f; }
    public void setMaturationThreshold(float mt) { int s = slot(); if (s >= 0) meta().maturationThreshold[s] = mt; }
    public void setAttackDamage(float d) { int s = slot(); if (s >= 0) meta().attackDamage[s] = d; }
    public void setDefense(float d) { int s = slot(); if (s >= 0) meta().defense[s] = d; }
    public float getMandibleWear() { int s = slot(); return s >= 0 ? meta().mandibleWear[s] : 0f; }

    // Package-private fast SoA mutators for EntityPhysiologyHelper
    void setHealthDirect(float h) { int s = slot(); if (s >= 0) dod().health[s] = h; }
    void advanceAge(float dt) { int s = slot(); if (s >= 0) cog().ageInSeconds[s] += dt; }
    void consumeEnergyDirect(float amt) { int s = slot(); if (s >= 0) dod().energy[s] -= amt; }
    void addHungerDirect(float amt) { int s = slot(); if (s >= 0) cog().hunger[s] += amt; }
    void addThirstDirect(float amt) { int s = slot(); if (s >= 0) cog().thirst[s] += amt; }
    void advanceMandibleWear(float amt) { int s = slot(); if (s >= 0) meta().mandibleWear[s] = Math.min(1f, meta().mandibleWear[s] + amt); }
    float getBaseAttackDamage() { int s = slot(); return s >= 0 ? meta().attackDamage[s] : 5f; }
    float getDefense() { int s = slot(); return s >= 0 ? meta().defense[s] : 0f; }

    public float getAmbientTemperatureC() { int s = slot(); return s >= 0 ? meta().ambientTemperatureC[s] : 24.0f; }
    public void setAmbientTemperatureC(float t) { int s = slot(); if (s >= 0) meta().ambientTemperatureC[s] = t; }
    public float getAmbientHumidityPercent() { int s = slot(); return s >= 0 ? meta().ambientHumidityPercent[s] : 80.0f; }
    public void setAmbientHumidityPercent(float h) { int s = slot(); if (s >= 0) meta().ambientHumidityPercent[s] = h; }
    public float getHumidity() { return getAmbientHumidityPercent(); }
    public float getJuvenileHormone() { int s = slot(); return s >= 0 ? meta().juvenileHormone[s] : 0.1f; }
    public void setJuvenileHormone(float jh) { int s = slot(); if (s >= 0) meta().juvenileHormone[s] = Math.max(0f, Math.min(1f, jh)); }
    public float getOctopamine() { int s = slot(); return s >= 0 ? meta().octopamine[s] : 0.5f; }
    public void setOctopamine(float oct) { int s = slot(); if (s >= 0) meta().octopamine[s] = Math.max(0f, Math.min(1f, oct)); }
    public float getEcdysone() { int s = slot(); return s >= 0 ? meta().ecdysone[s] : 0.2f; }
    public void setEcdysone(float ecd) { int s = slot(); if (s >= 0) meta().ecdysone[s] = Math.max(0f, Math.min(1f, ecd)); }
    public float getQ10ThermalFactor() { return EntityPhysiologyHelper.getQ10ThermalFactor(this); }
    public float getCurrentMovementSpeed() {
        if (canFly() && getZ() > getSurfaceElevation() + 0.1f) return getFlyingSpeed();
        AiState st = getState();
        if (st == AiState.FLEE || st == AiState.FLEEING || st == AiState.ATTACKING) return getRunningSpeed();
        return getWalkingSpeed();
    }

    // Sparse optional traits (0 bytes per entity unless accessed)
    public ChcProfileTrait getChcTrait() { return colony.getOrCreateTraits(entityId).getChcTrait(); }
    public SocialCropTrait getSocialCropTrait() { return colony.getOrCreateTraits(entityId).getSocialCropTrait(); }
    public TandemRunningTrait getTandemTrait() { return colony.getOrCreateTraits(entityId).getTandemTrait(); }
    public PathIntegrationTrait getPathIntegrationTrait() { return colony.getOrCreateTraits(entityId).getPathIntegrationTrait(); }
    public ChemicalDefenseTrait getChemicalDefenseTrait() { return colony.getOrCreateTraits(entityId).getChemicalDefenseTrait(); }
    public CircadianClockTrait getCircadianTrait() { return colony.getOrCreateTraits(entityId).getCircadianTrait(); }
    boolean hasChemicalDefenseTrait() { EntityTraitBundle b = colony.getTraitsIfPresent(entityId); return b != null && b.hasChemicalDefenseTrait(); }
    boolean hasCircadianTrait() { EntityTraitBundle b = colony.getTraitsIfPresent(entityId); return b != null && b.hasCircadianTrait(); }

    // CHC, Social Crop, Tandem, Path Integration, Chemical Defense, Circadian delegates
    public float[] getChcProfile() { return getChcTrait().getProfile(); }
    public void setChcProfile(float[] profile) { getChcTrait().setProfile(profile); }
    public float calculateChcDissimilarity(EntityRef other) { return other != null ? getChcTrait().calculateDissimilarity(other.getChcTrait()) : 1.0f; }
    public boolean isNestmateRecognized(EntityRef other) {
        if (other == null) return false;
        if (getColonyId() != null && getColonyId().equals(other.getColonyId())) return true;
        return getChcTrait().isNestmateRecognized(other.getChcTrait());
    }
    public void homogenizeChcProfile(EntityRef partner, float factor) { if (partner != null) getChcTrait().homogenize(partner.getChcTrait(), factor); }
    public float getSocialCropAmount() { return getSocialCropTrait().getAmount(); }
    public void setSocialCropAmount(float amount) { getSocialCropTrait().setAmount(amount); }
    public float getSocialCropCapacity() { return getSocialCropTrait().getCapacity(); }
    public void setSocialCropCapacity(float cap) { getSocialCropTrait().setCapacity(cap); }
    public ResourceType getSocialCropResourceType() { return getSocialCropTrait().getResourceType(); }
    public void setSocialCropResourceType(ResourceType type) { getSocialCropTrait().setResourceType(type); }
    public float fillSocialCrop(float amount, ResourceType type) { return getSocialCropTrait().fill(amount, type); }
    public float regurgitateSocialCrop(float amount) { return getSocialCropTrait().regurgitate(amount); }
    public TandemRole getTandemRole() { return getTandemTrait().getRole(); }
    public void setTandemRole(TandemRole role) { getTandemTrait().setRole(role); }
    public UUID getTandemPartnerId() { return getTandemTrait().getPartnerId(); }
    public void setTandemPartnerId(UUID id) { getTandemTrait().setPartnerId(id); }
    public long getLastTandemContactTick() { return getTandemTrait().getLastContactTick(); }
    public void setLastTandemContactTick(long tick) { getTandemTrait().setLastContactTick(tick); }
    public void pairTandem(EntityRef partner, boolean asLeader) {
        if (partner == null) return;
        getTandemTrait().pair(getId(), partner, asLeader);
        partner.getTandemTrait().pair(partner.getId(), this, !asLeader);
    }
    public void breakTandem() { getTandemTrait().reset(); }
    public boolean isTandemLeader() { return getTandemTrait().isLeader(); }
    public boolean isTandemFollower() { return getTandemTrait().isFollower(); }
    public float getPathIntegrationX() { return getPathIntegrationTrait().getX(); }
    public float getPathIntegrationY() { return getPathIntegrationTrait().getY(); }
    public void resetPathIntegration() { getPathIntegrationTrait().reset(); }
    public void integrateDisplacement(float dx, float dy) { getPathIntegrationTrait().integrate(dx, dy); }
    public float getPathIntegrationDistance() { return getPathIntegrationTrait().getDistance(); }
    public float getPathIntegrationReturnHeading() { return getPathIntegrationTrait().getReturnHeading(); }
    public float getFormicAcidGland() { return getChemicalDefenseTrait().getFormicAcidGland(); }
    public void refillFormicAcid(float amount) { getChemicalDefenseTrait().refillFormicAcid(amount); }
    public int getChemotacticBlindnessTicks() { return getChemicalDefenseTrait().getChemotacticBlindnessTicks(); }
    public void setChemotacticBlindnessTicks(int ticks) { getChemicalDefenseTrait().setChemotacticBlindnessTicks(ticks); }
    public boolean isChemotacticallyBlind() { return getChemicalDefenseTrait().isChemotacticallyBlind(); }
    public boolean sprayFormicAcid(EntityRef target, float distance) { return getChemicalDefenseTrait().spray(target, distance); }
    public float getCircadianPhase() { return getCircadianTrait().getPhase(); }
    public void setCircadianPhase(float phase) { getCircadianTrait().setPhase(phase); }
    public boolean isPolyphasicSleeping() { return getCircadianTrait().isPolyphasicSleeping(); }
    public void setPolyphasicSleeping(boolean sleeping) { getCircadianTrait().setPolyphasicSleeping(sleeping); }
    public boolean isNearHomeSurface(Colony col) {
        float hx = col != null ? col.getNestX() : getHomeX();
        float hy = col != null ? col.getNestY() : getHomeY();
        float dx = getX() - hx, dy = getY() - hy;
        float surfaceZ = (col != null && col.getTerrarium() != null) ? col.getTerrarium().getSurfaceElevation(getX(), getY()) : getSurfaceElevation();
        return (dx * dx + dy * dy) <= 9.0f && (getZ() >= surfaceZ - 1.5f || Math.abs(getZ() - surfaceZ) <= 1.5f);
    }
    public void depositEarthMound(Colony col) {
        setCarriedItem(CarriedItem.NONE);
        if (col != null && col.getTerrarium() != null) {
            Terrarium t = col.getTerrarium();
            int ix = Math.max(0, Math.min(t.getWidth() - 1, Math.round(getX())));
            int iy = Math.max(0, Math.min(t.getHeight() - 1, Math.round(getY())));
            int targetZ = Math.min(t.getDepth() - 1, (int) Math.floor(t.getSurfaceElevation(getX(), getY())));
            if (targetZ >= 0 && targetZ < t.getDepth()) t.setCell(TerrariumCell.earth(ix, iy, targetZ));
        }
    }

    public void updateJobByAge() {
        Caste c = getCaste();
        if (c == Caste.WORKER || c == Caste.FORAGER || c == Caste.NURSE) {
            float curAge = getAgeInSeconds();
            if (curAge < 300.0f) setJob(Job.NURSE);
            else if (curAge < 1000.0f) setJob(Job.GUARD);
            else setJob(Job.FORAGER);
        }
    }

    public void applyBiologicalCasteStats() { EntityPhysiologyHelper.applyBiologicalCasteStats(this); }
    public float getWalkingSpeed() { return EntityPhysiologyHelper.getWalkingSpeed(this); }
    public float getRunningSpeed() { return EntityPhysiologyHelper.getRunningSpeed(this); }
    public float getFlyingSpeed() { return EntityPhysiologyHelper.getFlyingSpeed(this); }
    public float getEffectiveMetabolismRate() { return EntityPhysiologyHelper.getEffectiveMetabolismRate(this); }
    public float getAttackDamage() { return EntityPhysiologyHelper.getAttackDamage(this); }
    public float getPayloadCapacity() { return EntityPhysiologyHelper.getPayloadCapacity(this); }
    public float getVisionDistance() { return EntityPhysiologyHelper.getVisionDistance(this); }
    public float getMaxLifespan() { return EntityPhysiologyHelper.getMaxLifespan(this); }
    public void move(float speedMult) { EntityPhysiologyHelper.move(this, speedMult); }
    public void turnTowards(float targetHeading, float turnRate) { EntityPhysiologyHelper.turnTowards(this, targetHeading, turnRate); }
    public void fly3D(float tx, float ty, float tz, float speed) { EntityPhysiologyHelper.fly3D(this, tx, ty, tz, speed); }
    public boolean harvestPlant(VegetationSystem.Plant plant) { return EntityPhysiologyHelper.harvestPlant(this, plant); }
    public void tick(float deltaSeconds) { EntityPhysiologyHelper.tick(this, deltaSeconds); }
    public void tick() { tick(SimulationTimeConverter.STEP_60HZ_SECONDS); }
    public boolean takeDamage(float amount) { return takeDamage(amount, "Physical Trauma / Damage"); }
    public boolean takeDamage(float amount, String cause) { return EntityPhysiologyHelper.takeDamage(this, amount, cause); }
    public void takeDamage(float amount, EntityRef attacker) { EntityPhysiologyHelper.takeDamageFromAttacker(this, amount, attacker); }
    public void heal(float amount) { if (isAlive()) setHealthDirect(Math.min(getMaxHealth(), getHealth() + amount)); }
    public ActionResult executeAction(Action action, Colony col) { return EntityPhysiologyHelper.executeAction(this, action, col); }
    public void initializeGenetics(Random rng) { EntityPhysiologyHelper.inheritGenetics(this, null, null, rng); }
    public void inheritGenetics(EntityRef p1, EntityRef p2, Random rng) { EntityPhysiologyHelper.inheritGenetics(this, p1, p2, rng); }
    public void update(ConstructionManager cm, float deltaSeconds) {
        if (!isAlive() || getLifeStage() != LifeStage.ADULT) return;
        EntityPhysiologyHelper.jobUpdate(this, cm);
        tick(deltaSeconds);
    }
    public void update(ConstructionManager cm) { update(cm, SimulationTimeConverter.STEP_60HZ_SECONDS); }
    public SensorySample sampleSensoryEnvironment(Terrarium t, WeatherSystem w) { return EntityPhysiologyHelper.sampleSensoryEnvironment(this, t, w); }
    public String getActiveBehaviorsSummary() { return EntityPhysiologyHelper.getActiveBehaviorsSummary(getSpecies()); }

    public void die() {
        String cod = getCauseOfDeath();
        die(cod);
    }
    public void die(String cause) {
        int s = slot();
        if (s >= 0) {
            dod().despawnSlot(s);
            String cur = meta().causeOfDeath[s];
            if (cur == null || "Inconnue".equals(cur) || "UNKNOWN".equalsIgnoreCase(cur)) {
                meta().causeOfDeath[s] = (cause != null && !cause.isBlank()) ? cause : "Old Age / Natural Exhaustion";
            }
        }
    }
    public String getCauseOfDeath() {
        int s = slot();
        String cur = s >= 0 ? meta().causeOfDeath[s] : null;
        return (cur == null || "Inconnue".equals(cur) || "UNKNOWN".equalsIgnoreCase(cur)) ? "Old Age / Natural Exhaustion" : cur;
    }
}
