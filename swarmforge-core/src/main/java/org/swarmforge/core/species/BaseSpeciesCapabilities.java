/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.species;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.BitSet;
import java.util.EnumSet;
import java.util.Set;

/**
 * Base ethological capability traits backed by a single {@link BitSet} indexed by {@link SpeciesCapability}
 * (Batches I to VIII). Eliminates per-species boolean field overhead while preserving full JSON compatibility.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class BaseSpeciesCapabilities implements Species {

    @JsonIgnore
    protected final BitSet capabilitiesBitSet = new BitSet(SpeciesCapability.values().length);

    protected BaseSpeciesCapabilities() {
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_NECROPHORESIS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_MANDIBULAR_WEAR_POLYETHISM.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_ROYAL_PHEROMONE_INHIBITION.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_ALLOGROOMING.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_THERMAL_TRAIL_DECAY.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_DETECT_HYDROSTATIC_PRESSURE.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_OLEIC_ACID_THRESHOLD_NECROPHORESIS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_SELF_ISOLATE_WHEN_INFECTED.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_TRIGGER_EMERGENCY_SWARMING.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_WATER_TROPHALLAXIS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_SORT_EXTERNAL_REFUSE_PITS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_EMERGENCY_ESCAPE_PHEROMONE.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_CASTE_RATIO_PHEROMONE_INHIBITION.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_REPAIR_BREACHES_CLAY.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_DEPLETING_TRAIL_PHEROMONE.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_RECYCLE_INVIABLE_EGGS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_HARMONIZE_CHC_GESTALT.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_HARVEST_DEW_CONDENSATION.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_EXOSKELETON_ANTI_FUNGAL_PATROL.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_TRANSPORT_CHAIN_BROOD.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_TROPHALLACTIC_OVARY_INHIBITION.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_ENCAPSULATE_LARGE_INTRUDERS_CLAY.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_RELAY_SEED_TRANSPORT.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.HAS_PREY_SIZE_SELECTIVE_PHEROMONES.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_DRY_LARVAE_WOOD_DUST.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_FANOUT_ESCAPE_FORMIC_ACID.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_NOURISH_VIRGIN_QUEENS_PRE_FLIGHT.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PLUG_HONEY_STORES_BRICKS.ordinal());
    }

    /** Returns a snapshot {@link EnumSet} of all active capabilities for this species. */
    @JsonIgnore
    public Set<SpeciesCapability> getCapabilitySet() {
        EnumSet<SpeciesCapability> set = EnumSet.noneOf(SpeciesCapability.class);
        SpeciesCapability[] all = SpeciesCapability.values();
        for (int i = capabilitiesBitSet.nextSetBit(0); i >= 0 && i < all.length; i = capabilitiesBitSet.nextSetBit(i + 1)) {
            set.add(all[i]);
        }
        return set;
    }

    /** Checks whether this species possesses the specified capability in O(1). */
    public boolean hasCapability(SpeciesCapability cap) {
        return cap != null && capabilitiesBitSet.get(cap.ordinal());
    }

    /** Sets or clears a capability flag in the backing {@link BitSet}. */
    public void setCapability(SpeciesCapability cap, boolean enabled) {
        if (cap != null) capabilitiesBitSet.set(cap.ordinal(), enabled);
    }

    @Override public boolean canPerformBiostructures() { return hasCapability(SpeciesCapability.CAN_PERFORM_BIOSTRUCTURES); }
    public void setCanPerformBiostructures(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_BIOSTRUCTURES, val); }
    @Override public boolean canPerformNecrophoresis() { return hasCapability(SpeciesCapability.CAN_PERFORM_NECROPHORESIS); }
    public void setCanPerformNecrophoresis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_NECROPHORESIS, val); }
    @Override public boolean canPerformSocialThermoregulation() { return hasCapability(SpeciesCapability.CAN_PERFORM_SOCIAL_THERMOREGULATION); }
    public void setCanPerformSocialThermoregulation(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_SOCIAL_THERMOREGULATION, val); }
    @Override public boolean isUnicolonial() { return hasCapability(SpeciesCapability.IS_UNICOLONIAL); }
    public void setIsUnicolonial(boolean val) { setCapability(SpeciesCapability.IS_UNICOLONIAL, val); }
    @Override public boolean hasMandibularWearPolyethism() { return hasCapability(SpeciesCapability.HAS_MANDIBULAR_WEAR_POLYETHISM); }
    public void setHasMandibularWearPolyethism(boolean val) { setCapability(SpeciesCapability.HAS_MANDIBULAR_WEAR_POLYETHISM, val); }
    @Override public boolean canPerformTandemRunning() { return hasCapability(SpeciesCapability.CAN_PERFORM_TANDEM_RUNNING); }
    public void setCanPerformTandemRunning(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_TANDEM_RUNNING, val); }
    @Override public boolean canPerformWaggleDance() { return hasCapability(SpeciesCapability.CAN_PERFORM_WAGGLE_DANCE); }
    public void setCanPerformWaggleDance(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_WAGGLE_DANCE, val); }
    @Override public boolean canPerformLarvalSalivaryTrophallaxis() { return hasCapability(SpeciesCapability.CAN_PERFORM_LARVAL_SALIVARY_TROPHALLAXIS); }
    public void setCanPerformLarvalSalivaryTrophallaxis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_LARVAL_SALIVARY_TROPHALLAXIS, val); }
    @Override public boolean hasTermiteGutSymbiosis() { return hasCapability(SpeciesCapability.HAS_TERMITE_GUT_SYMBIOSIS); }
    public void setHasTermiteGutSymbiosis(boolean val) { setCapability(SpeciesCapability.HAS_TERMITE_GUT_SYMBIOSIS, val); }
    @Override public boolean canFarmAphids() { return hasCapability(SpeciesCapability.CAN_FARM_APHIDS); }
    public void setCanFarmAphids(boolean val) { setCapability(SpeciesCapability.CAN_FARM_APHIDS, val); }
    @Override public boolean canFarmFungus() { return hasCapability(SpeciesCapability.CAN_FARM_FUNGUS) || hasCapability(SpeciesCapability.CAN_WEED_FUNGUS_GARDEN) || "FUNGUS".equalsIgnoreCase(getPrimaryDiet()); }
    public void setCanFarmFungus(boolean val) { setCapability(SpeciesCapability.CAN_FARM_FUNGUS, val); }
    @Override public boolean hasRoyalPheromoneInhibition() { return hasCapability(SpeciesCapability.HAS_ROYAL_PHEROMONE_INHIBITION); }
    public void setHasRoyalPheromoneInhibition(boolean val) { setCapability(SpeciesCapability.HAS_ROYAL_PHEROMONE_INHIBITION, val); }
    @Override public boolean canDrumSubstrate() { return hasCapability(SpeciesCapability.CAN_DRUM_SUBSTRATE); }
    public void setCanDrumSubstrate(boolean val) { setCapability(SpeciesCapability.CAN_DRUM_SUBSTRATE, val); }
    @Override public boolean isPolycalic() { return hasCapability(SpeciesCapability.IS_POLYCALIC); }
    public void setIsPolycalic(boolean val) { setCapability(SpeciesCapability.IS_POLYCALIC, val); }
    @Override public boolean canCollectPropolis() { return hasCapability(SpeciesCapability.CAN_COLLECT_PROPOLIS); }
    public void setCanCollectPropolis(boolean val) { setCapability(SpeciesCapability.CAN_COLLECT_PROPOLIS, val); }
    @Override public boolean canSewLeavesWithLarvalSilk() { return hasCapability(SpeciesCapability.CAN_SEW_LEAVES_WITH_LARVAL_SILK); }
    public void setCanSewLeavesWithLarvalSilk(boolean val) { setCapability(SpeciesCapability.CAN_SEW_LEAVES_WITH_LARVAL_SILK, val); }
    @Override public boolean canWeedFungusGarden() { return hasCapability(SpeciesCapability.CAN_WEED_FUNGUS_GARDEN); }
    public void setCanWeedFungusGarden(boolean val) { setCapability(SpeciesCapability.CAN_WEED_FUNGUS_GARDEN, val); }
    @Override public boolean canMakeStercoralCement() { return hasCapability(SpeciesCapability.CAN_MAKE_STERCORAL_CEMENT); }
    public void setCanMakeStercoralCement(boolean val) { setCapability(SpeciesCapability.CAN_MAKE_STERCORAL_CEMENT, val); }
    @Override public boolean hasProctodealTrophallaxis() { return hasCapability(SpeciesCapability.HAS_PROCTODEAL_TROPHALLAXIS); }
    public void setHasProctodealTrophallaxis(boolean val) { setCapability(SpeciesCapability.HAS_PROCTODEAL_TROPHALLAXIS, val); }
    @Override public boolean canPerformPhragmosis() { return hasCapability(SpeciesCapability.CAN_PERFORM_PHRAGMOSIS); }
    public void setCanPerformPhragmosis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_PHRAGMOSIS, val); }
    @Override public boolean canPerformEvaporativeCooling() { return hasCapability(SpeciesCapability.CAN_PERFORM_EVAPORATIVE_COOLING); }
    public void setCanPerformEvaporativeCooling(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_EVAPORATIVE_COOLING, val); }
    @Override public boolean hasTrapJawMechanism() { return hasCapability(SpeciesCapability.HAS_TRAP_JAW_MECHANISM); }
    public void setHasTrapJawMechanism(boolean val) { setCapability(SpeciesCapability.HAS_TRAP_JAW_MECHANISM, val); }
    @Override public boolean isSlaveMakingSpecies() { return hasCapability(SpeciesCapability.IS_SLAVE_MAKING_SPECIES); }
    public void setIsSlaveMakingSpecies(boolean val) { setCapability(SpeciesCapability.IS_SLAVE_MAKING_SPECIES, val); }
    @Override public boolean canFormLivingBivouac() { return hasCapability(SpeciesCapability.CAN_FORM_LIVING_BIVOUAC); }
    public void setCanFormLivingBivouac(boolean val) { setCapability(SpeciesCapability.CAN_FORM_LIVING_BIVOUAC, val); }
    @Override public boolean hasSolarOrientedMound() { return hasCapability(SpeciesCapability.HAS_SOLAR_ORIENTED_MOUND); }
    public void setHasSolarOrientedMound(boolean val) { setCapability(SpeciesCapability.HAS_SOLAR_ORIENTED_MOUND, val); }
    @Override public boolean canPerformAllogrooming() { return hasCapability(SpeciesCapability.CAN_PERFORM_ALLOGROOMING); }
    public void setCanPerformAllogrooming(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_ALLOGROOMING, val); }
    @Override public boolean canPerformTrembleDance() { return hasCapability(SpeciesCapability.CAN_PERFORM_TREMBLE_DANCE); }
    public void setCanPerformTrembleDance(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_TREMBLE_DANCE, val); }
    @Override public boolean hasThermalTrailDecay() { return hasCapability(SpeciesCapability.HAS_THERMAL_TRAIL_DECAY); }
    public void setHasThermalTrailDecay(boolean val) { setCapability(SpeciesCapability.HAS_THERMAL_TRAIL_DECAY, val); }
    @Override public boolean canPerformThoracicIncubation() { return hasCapability(SpeciesCapability.CAN_PERFORM_THORACIC_INCUBATION); }
    public void setCanPerformThoracicIncubation(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_THORACIC_INCUBATION, val); }
    @Override public boolean canPerformRitualJousting() { return hasCapability(SpeciesCapability.CAN_PERFORM_RITUAL_JOUSTING); }
    public void setCanPerformRitualJousting(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_RITUAL_JOUSTING, val); }
    @Override public boolean hasTerritorialRepellentPheromone() { return hasCapability(SpeciesCapability.HAS_TERRITORIAL_REPELLENT_PHEROMONE); }
    public void setHasTerritorialRepellentPheromone(boolean val) { setCapability(SpeciesCapability.HAS_TERRITORIAL_REPELLENT_PHEROMONE, val); }
    @Override public boolean canDetectHydrostaticPressure() { return hasCapability(SpeciesCapability.CAN_DETECT_HYDROSTATIC_PRESSURE); }
    public void setCanDetectHydrostaticPressure(boolean val) { setCapability(SpeciesCapability.CAN_DETECT_HYDROSTATIC_PRESSURE, val); }
    @Override public boolean isRobberBeeSpecies() { return hasCapability(SpeciesCapability.IS_ROBBER_BEE_SPECIES); }
    public void setIsRobberBeeSpecies(boolean val) { setCapability(SpeciesCapability.IS_ROBBER_BEE_SPECIES, val); }
    @Override public boolean canStridulateRescueCall() { return hasCapability(SpeciesCapability.CAN_STRIDULATE_RESCUE_CALL); }
    public void setCanStridulateRescueCall(boolean val) { setCapability(SpeciesCapability.CAN_STRIDULATE_RESCUE_CALL, val); }
    @Override public boolean isHoneypotStorageCaste() { return hasCapability(SpeciesCapability.IS_HONEYPOT_STORAGE_CASTE); }
    public void setIsHoneypotStorageCaste(boolean val) { setCapability(SpeciesCapability.IS_HONEYPOT_STORAGE_CASTE, val); }
    @Override public boolean canPlugContaminatedGalleries() { return hasCapability(SpeciesCapability.CAN_PLUG_CONTAMINATED_GALLERIES); }
    public void setCanPlugContaminatedGalleries(boolean val) { setCapability(SpeciesCapability.CAN_PLUG_CONTAMINATED_GALLERIES, val); }
    @Override public boolean hasOleicAcidThresholdNecrophoresis() { return hasCapability(SpeciesCapability.HAS_OLEIC_ACID_THRESHOLD_NECROPHORESIS); }
    public void setHasOleicAcidThresholdNecrophoresis(boolean val) { setCapability(SpeciesCapability.HAS_OLEIC_ACID_THRESHOLD_NECROPHORESIS, val); }
    @Override public boolean hasUVPolarizedLightNavigation() { return hasCapability(SpeciesCapability.HAS_UV_POLARIZED_LIGHT_NAVIGATION); }
    public void setHasUVPolarizedLightNavigation(boolean val) { setCapability(SpeciesCapability.HAS_UV_POLARIZED_LIGHT_NAVIGATION, val); }
    @Override public boolean canPerformThermalBalling() { return hasCapability(SpeciesCapability.CAN_PERFORM_THERMAL_BALLING); }
    public void setCanPerformThermalBalling(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_THERMAL_BALLING, val); }
    @Override public boolean canFormLivingRaft() { return hasCapability(SpeciesCapability.CAN_FORM_LIVING_RAFT); }
    public void setCanFormLivingRaft(boolean val) { setCapability(SpeciesCapability.CAN_FORM_LIVING_RAFT, val); }
    @Override public boolean canInhabitDomatia() { return hasCapability(SpeciesCapability.CAN_INHABIT_DOMATIA); }
    public void setCanInhabitDomatia(boolean val) { setCapability(SpeciesCapability.CAN_INHABIT_DOMATIA, val); }
    @Override public boolean canSelfIsolateWhenInfected() { return hasCapability(SpeciesCapability.CAN_SELF_ISOLATE_WHEN_INFECTED); }
    public void setCanSelfIsolateWhenInfected(boolean val) { setCapability(SpeciesCapability.CAN_SELF_ISOLATE_WHEN_INFECTED, val); }
    @Override public boolean canSprayFormicResinDisinfectant() { return hasCapability(SpeciesCapability.CAN_SPRAY_FORMIC_RESIN_DISINFECTANT); }
    public void setCanSprayFormicResinDisinfectant(boolean val) { setCapability(SpeciesCapability.CAN_SPRAY_FORMIC_RESIN_DISINFECTANT, val); }
    @Override public boolean canTriggerEmergencySwarming() { return hasCapability(SpeciesCapability.CAN_TRIGGER_EMERGENCY_SWARMING); }
    public void setCanTriggerEmergencySwarming(boolean val) { setCapability(SpeciesCapability.CAN_TRIGGER_EMERGENCY_SWARMING, val); }
    @Override public boolean canConstructClayPillars() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_CLAY_PILLARS); }
    public void setCanConstructClayPillars(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_CLAY_PILLARS, val); }
    @Override public boolean canDeGermStoredSeeds() { return hasCapability(SpeciesCapability.CAN_DE_GERM_STORED_SEEDS); }
    public void setCanDeGermStoredSeeds(boolean val) { setCapability(SpeciesCapability.CAN_DE_GERM_STORED_SEEDS, val); }
    @Override public boolean canPerformQueenPiping() { return hasCapability(SpeciesCapability.CAN_PERFORM_QUEEN_PIPING); }
    public void setCanPerformQueenPiping(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_QUEEN_PIPING, val); }
    @Override public boolean canPerformWaterTrophallaxis() { return hasCapability(SpeciesCapability.CAN_PERFORM_WATER_TROPHALLAXIS); }
    public void setCanPerformWaterTrophallaxis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_WATER_TROPHALLAXIS, val); }
    @Override public boolean canEnforceAphidSanitaryCordon() { return hasCapability(SpeciesCapability.CAN_ENFORCE_APHID_SANITARY_CORDON); }
    public void setCanEnforceAphidSanitaryCordon(boolean val) { setCapability(SpeciesCapability.CAN_ENFORCE_APHID_SANITARY_CORDON, val); }
    @Override public boolean canFormLivingBridges() { return hasCapability(SpeciesCapability.CAN_FORM_LIVING_BRIDGES); }
    public void setCanFormLivingBridges(boolean val) { setCapability(SpeciesCapability.CAN_FORM_LIVING_BRIDGES, val); }
    @Override public boolean canEmitAcousticPreySurge() { return hasCapability(SpeciesCapability.CAN_EMIT_ACOUSTIC_PREY_SURGE); }
    public void setCanEmitAcousticPreySurge(boolean val) { setCapability(SpeciesCapability.CAN_EMIT_ACOUSTIC_PREY_SURGE, val); }
    @Override public boolean canSortExternalRefusePits() { return hasCapability(SpeciesCapability.CAN_SORT_EXTERNAL_REFUSE_PITS); }
    public void setCanSortExternalRefusePits(boolean val) { setCapability(SpeciesCapability.CAN_SORT_EXTERNAL_REFUSE_PITS, val); }
    @Override public boolean canCultivateWoodFungus() { return hasCapability(SpeciesCapability.CAN_CULTIVATE_WOOD_FUNGUS); }
    public void setCanCultivateWoodFungus(boolean val) { setCapability(SpeciesCapability.CAN_CULTIVATE_WOOD_FUNGUS, val); }
    @Override public boolean hasEmergencyEscapePheromone() { return hasCapability(SpeciesCapability.HAS_EMERGENCY_ESCAPE_PHEROMONE); }
    public void setHasEmergencyEscapePheromone(boolean val) { setCapability(SpeciesCapability.HAS_EMERGENCY_ESCAPE_PHEROMONE, val); }
    @Override public boolean canSealQueenChamberWax() { return hasCapability(SpeciesCapability.CAN_SEAL_QUEEN_CHAMBER_WAX); }
    public void setCanSealQueenChamberWax(boolean val) { setCapability(SpeciesCapability.CAN_SEAL_QUEEN_CHAMBER_WAX, val); }
    @Override public boolean hasCasteRatioPheromoneInhibition() { return hasCapability(SpeciesCapability.HAS_CASTE_RATIO_PHEROMONE_INHIBITION); }
    public void setHasCasteRatioPheromoneInhibition(boolean val) { setCapability(SpeciesCapability.HAS_CASTE_RATIO_PHEROMONE_INHIBITION, val); }
    @Override public boolean canPerformSuctionEscapePosture() { return hasCapability(SpeciesCapability.CAN_PERFORM_SUCTION_ESCAPE_POSTURE); }
    public void setCanPerformSuctionEscapePosture(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_SUCTION_ESCAPE_POSTURE, val); }
    @Override public boolean canStridulateQueenRecognition() { return hasCapability(SpeciesCapability.CAN_STRIDULATE_QUEEN_RECOGNITION); }
    public void setCanStridulateQueenRecognition(boolean val) { setCapability(SpeciesCapability.CAN_STRIDULATE_QUEEN_RECOGNITION, val); }
    @Override public boolean canPerformPulsatileVentilation() { return hasCapability(SpeciesCapability.CAN_PERFORM_PULSATILE_VENTILATION); }
    public void setCanPerformPulsatileVentilation(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_PULSATILE_VENTILATION, val); }
    @Override public boolean canRepairBreachesClay() { return hasCapability(SpeciesCapability.CAN_REPAIR_BREACHES_CLAY); }
    public void setCanRepairBreachesClay(boolean val) { setCapability(SpeciesCapability.CAN_REPAIR_BREACHES_CLAY, val); }
    @Override public boolean hasDepletingTrailPheromone() { return hasCapability(SpeciesCapability.HAS_DEPLETING_TRAIL_PHEROMONE); }
    public void setHasDepletingTrailPheromone(boolean val) { setCapability(SpeciesCapability.HAS_DEPLETING_TRAIL_PHEROMONE, val); }
    @Override public boolean canRecycleInviableEggs() { return hasCapability(SpeciesCapability.CAN_RECYCLE_INVIABLE_EGGS); }
    public void setCanRecycleInviableEggs(boolean val) { setCapability(SpeciesCapability.CAN_RECYCLE_INVIABLE_EGGS, val); }
    @Override public boolean canQuarantineInvasiveParasites() { return hasCapability(SpeciesCapability.CAN_QUARANTINE_INVASIVE_PARASITES); }
    public void setCanQuarantineInvasiveParasites(boolean val) { setCapability(SpeciesCapability.CAN_QUARANTINE_INVASIVE_PARASITES, val); }
    @Override public boolean canPerformArborealGlidingEscape() { return hasCapability(SpeciesCapability.CAN_PERFORM_ARBOREAL_GLIDING_ESCAPE); }
    public void setCanPerformArborealGlidingEscape(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_ARBOREAL_GLIDING_ESCAPE, val); }
    @Override public boolean canPerformSolarBroodBasking() { return hasCapability(SpeciesCapability.CAN_PERFORM_SOLAR_BROOD_BASKING); }
    public void setCanPerformSolarBroodBasking(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_SOLAR_BROOD_BASKING, val); }
    @Override public boolean canHarmonizeChcGestalt() { return hasCapability(SpeciesCapability.CAN_HARMONIZE_CHC_GESTALT); }
    public void setCanHarmonizeChcGestalt(boolean val) { setCapability(SpeciesCapability.CAN_HARMONIZE_CHC_GESTALT, val); }
    @Override public boolean canConstructCollapsiblePitTraps() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_COLLAPSIBLE_PIT_TRAPS); }
    public void setCanConstructCollapsiblePitTraps(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_COLLAPSIBLE_PIT_TRAPS, val); }
    @Override public boolean canHarvestDewCondensation() { return hasCapability(SpeciesCapability.CAN_HARVEST_DEW_CONDENSATION); }
    public void setCanHarvestDewCondensation(boolean val) { setCapability(SpeciesCapability.CAN_HARVEST_DEW_CONDENSATION, val); }
    @Override public boolean canPerformExoskeletonAntiFungalPatrol() { return hasCapability(SpeciesCapability.CAN_PERFORM_EXOSKELETON_ANTI_FUNGAL_PATROL); }
    public void setCanPerformExoskeletonAntiFungalPatrol(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_EXOSKELETON_ANTI_FUNGAL_PATROL, val); }
    @Override public boolean canPerformGuardShiftVibrationalWhisper() { return hasCapability(SpeciesCapability.CAN_PERFORM_GUARD_SHIFT_VIBRATIONAL_WHISPER); }
    public void setCanPerformGuardShiftVibrationalWhisper(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_GUARD_SHIFT_VIBRATIONAL_WHISPER, val); }
    @Override public boolean canConstructThermoregulatedConduits() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_THERMOREGULATED_CONDUITS); }
    public void setCanConstructThermoregulatedConduits(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_THERMOREGULATED_CONDUITS, val); }
    @Override public boolean canRaidToxicPlantResin() { return hasCapability(SpeciesCapability.CAN_RAID_TOXIC_PLANT_RESIN); }
    public void setCanRaidToxicPlantResin(boolean val) { setCapability(SpeciesCapability.CAN_RAID_TOXIC_PLANT_RESIN, val); }
    @Override public boolean canApplyDustSubstrateCamouflage() { return hasCapability(SpeciesCapability.CAN_APPLY_DUST_SUBSTRATE_CAMOUFLAGE); }
    public void setCanApplyDustSubstrateCamouflage(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_DUST_SUBSTRATE_CAMOUFLAGE, val); }
    @Override public boolean canTransportChainBrood() { return hasCapability(SpeciesCapability.CAN_TRANSPORT_CHAIN_BROOD); }
    public void setCanTransportChainBrood(boolean val) { setCapability(SpeciesCapability.CAN_TRANSPORT_CHAIN_BROOD, val); }
    @Override public boolean hasTrophallacticOvaryInhibition() { return hasCapability(SpeciesCapability.HAS_TROPHALLACTIC_OVARY_INHIBITION); }
    public void setHasTrophallacticOvaryInhibition(boolean val) { setCapability(SpeciesCapability.HAS_TROPHALLACTIC_OVARY_INHIBITION, val); }
    @Override public boolean canPerformDroughtVibratoDance() { return hasCapability(SpeciesCapability.CAN_PERFORM_DROUGHT_VIBRATO_DANCE); }
    public void setCanPerformDroughtVibratoDance(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_DROUGHT_VIBRATO_DANCE, val); }
    @Override public boolean canEncapsulateLargeIntrudersClay() { return hasCapability(SpeciesCapability.CAN_ENCAPSULATE_LARGE_INTRUDERS_CLAY); }
    public void setCanEncapsulateLargeIntrudersClay(boolean val) { setCapability(SpeciesCapability.CAN_ENCAPSULATE_LARGE_INTRUDERS_CLAY, val); }
    @Override public boolean canConstructPhonicIsolationChambers() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_PHONIC_ISOLATION_CHAMBERS); }
    public void setCanConstructPhonicIsolationChambers(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_PHONIC_ISOLATION_CHAMBERS, val); }
    @Override public boolean canApplyHydrophobicTrailCoating() { return hasCapability(SpeciesCapability.CAN_APPLY_HYDROPHOBIC_TRAIL_COATING); }
    public void setCanApplyHydrophobicTrailCoating(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_HYDROPHOBIC_TRAIL_COATING, val); }
    @Override public boolean canConsumeFermentedSapAnesthetic() { return hasCapability(SpeciesCapability.CAN_CONSUME_FERMENTED_SAP_ANESTHETIC); }
    public void setCanConsumeFermentedSapAnesthetic(boolean val) { setCapability(SpeciesCapability.CAN_CONSUME_FERMENTED_SAP_ANESTHETIC, val); }
    @Override public boolean canPerformRelaySeedTransport() { return hasCapability(SpeciesCapability.CAN_PERFORM_RELAY_SEED_TRANSPORT); }
    public void setCanPerformRelaySeedTransport(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_RELAY_SEED_TRANSPORT, val); }
    @Override public boolean hasPreySizeSelectivePheromones() { return hasCapability(SpeciesCapability.HAS_PREY_SIZE_SELECTIVE_PHEROMONES); }
    public void setHasPreySizeSelectivePheromones(boolean val) { setCapability(SpeciesCapability.HAS_PREY_SIZE_SELECTIVE_PHEROMONES, val); }
    @Override public boolean canDryLarvaeWoodDust() { return hasCapability(SpeciesCapability.CAN_DRY_LARVAE_WOOD_DUST); }
    public void setCanDryLarvaeWoodDust(boolean val) { setCapability(SpeciesCapability.CAN_DRY_LARVAE_WOOD_DUST, val); }
    @Override public boolean canPerformFanoutEscapeFormicAcid() { return hasCapability(SpeciesCapability.CAN_PERFORM_FANOUT_ESCAPE_FORMIC_ACID); }
    public void setCanPerformFanoutEscapeFormicAcid(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_FANOUT_ESCAPE_FORMIC_ACID, val); }
    @Override public boolean canEmitMoundOverheatVibrato() { return hasCapability(SpeciesCapability.CAN_EMIT_MOUND_OVERHEAT_VIBRATO); }
    public void setCanEmitMoundOverheatVibrato(boolean val) { setCapability(SpeciesCapability.CAN_EMIT_MOUND_OVERHEAT_VIBRATO, val); }
    @Override public boolean canNourishVirginQueensPreFlight() { return hasCapability(SpeciesCapability.CAN_NOURISH_VIRGIN_QUEENS_PRE_FLIGHT); }
    public void setCanNourishVirginQueensPreFlight(boolean val) { setCapability(SpeciesCapability.CAN_NOURISH_VIRGIN_QUEENS_PRE_FLIGHT, val); }
    @Override public boolean canPlugHoneyStoresBricks() { return hasCapability(SpeciesCapability.CAN_PLUG_HONEY_STORES_BRICKS); }
    public void setCanPlugHoneyStoresBricks(boolean val) { setCapability(SpeciesCapability.CAN_PLUG_HONEY_STORES_BRICKS, val); }
}
