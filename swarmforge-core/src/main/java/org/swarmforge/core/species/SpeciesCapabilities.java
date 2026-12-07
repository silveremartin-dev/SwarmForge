/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.species;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.BitSet;

/**
 * Extended ethological capability traits (Batches IX to XVII) and academic aliases,
 * backed exclusively by {@link BaseSpeciesCapabilities#capabilitiesBitSet}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class SpeciesCapabilities extends BaseSpeciesCapabilities {

    protected SpeciesCapabilities() {
        super();
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_ANTENNAL_DUST_GROOMING.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_DANCE_VIBRATO_HATCHING_ENTHUSIASM.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_SYNTHESIZE_GLYCEROL_CRYOPROTECTION.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_TRANSPORT_INJURED_PHEROMONAL_STRETCHER.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_RITUAL_MANDIBULAR_WRESTLING.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_CULTIVATE_STREPTOMYCES_ANTIBIOTICS.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_NAVIGATE_POLARIZED_TWILIGHT_UV.ordinal());
        capabilitiesBitSet.set(SpeciesCapability.CAN_PERFORM_PEDESTRIAN_SWARM_BUDDING.ordinal());
    }

    @Override public boolean canHuntNocturnalInfrared() { return hasCapability(SpeciesCapability.CAN_HUNT_NOCTURNAL_INFRARED); }
    public void setCanHuntNocturnalInfrared(boolean val) { setCapability(SpeciesCapability.CAN_HUNT_NOCTURNAL_INFRARED, val); }
    @Override public boolean canWeaveLarvalSilkCanopyBridges() { return hasCapability(SpeciesCapability.CAN_WEAVE_LARVAL_SILK_CANOPY_BRIDGES); }
    public void setCanWeaveLarvalSilkCanopyBridges(boolean val) { setCapability(SpeciesCapability.CAN_WEAVE_LARVAL_SILK_CANOPY_BRIDGES, val); }
    @Override public boolean canStridulateEggLayingSynchronization() { return hasCapability(SpeciesCapability.CAN_STRIDULATE_EGG_LAYING_SYNCHRONIZATION); }
    public void setCanStridulateEggLayingSynchronization(boolean val) { setCapability(SpeciesCapability.CAN_STRIDULATE_EGG_LAYING_SYNCHRONIZATION, val); }
    @Override public boolean canPerformAntennalDustGrooming() { return hasCapability(SpeciesCapability.CAN_PERFORM_ANTENNAL_DUST_GROOMING); }
    public void setCanPerformAntennalDustGrooming(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_ANTENNAL_DUST_GROOMING, val); }
    @Override public boolean canForageSaltCrystalsOsmoregulation() { return hasCapability(SpeciesCapability.CAN_FORAGE_SALT_CRYSTALS_OSMOREGULATION); }
    public void setCanForageSaltCrystalsOsmoregulation(boolean val) { setCapability(SpeciesCapability.CAN_FORAGE_SALT_CRYSTALS_OSMOREGULATION, val); }
    @Override public boolean canConstructRainEvacuationSiphons() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_RAIN_EVACUATION_SIPHONS); }
    public void setCanConstructRainEvacuationSiphons(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_RAIN_EVACUATION_SIPHONS, val); }
    @Override public boolean canAbsorbHostPlantChemicalCamouflage() { return hasCapability(SpeciesCapability.CAN_ABSORB_HOST_PLANT_CHEMICAL_CAMOUFLAGE); }
    public void setCanAbsorbHostPlantChemicalCamouflage(boolean val) { setCapability(SpeciesCapability.CAN_ABSORB_HOST_PLANT_CHEMICAL_CAMOUFLAGE, val); }
    @Override public boolean canDepositSulfurDustAntiMitePatrol() { return hasCapability(SpeciesCapability.CAN_DEPOSIT_SULFUR_DUST_ANTI_MITE_PATROL); }
    public void setCanDepositSulfurDustAntiMitePatrol(boolean val) { setCapability(SpeciesCapability.CAN_DEPOSIT_SULFUR_DUST_ANTI_MITE_PATROL, val); }
    @Override public boolean canDanceVibratoHatchingEnthusiasm() { return hasCapability(SpeciesCapability.CAN_DANCE_VIBRATO_HATCHING_ENTHUSIASM); }
    public void setCanDanceVibratoHatchingEnthusiasm(boolean val) { setCapability(SpeciesCapability.CAN_DANCE_VIBRATO_HATCHING_ENTHUSIASM, val); }
    @Override public boolean canResinMummifyNymphalChambers() { return hasCapability(SpeciesCapability.CAN_RESIN_MUMMIFY_NYMPHAL_CHAMBERS); }
    public void setCanResinMummifyNymphalChambers(boolean val) { setCapability(SpeciesCapability.CAN_RESIN_MUMMIFY_NYMPHAL_CHAMBERS, val); }
    @Override public boolean canExcavatePitfallTraps() { return hasCapability(SpeciesCapability.CAN_EXCAVATE_PITFALL_TRAPS); }
    public void setCanExcavatePitfallTraps(boolean val) { setCapability(SpeciesCapability.CAN_EXCAVATE_PITFALL_TRAPS, val); }
    @Override public boolean canSynthesizeGlycerolCryoprotection() { return hasCapability(SpeciesCapability.CAN_SYNTHESIZE_GLYCEROL_CRYOPROTECTION); }
    public void setCanSynthesizeGlycerolCryoprotection(boolean val) { setCapability(SpeciesCapability.CAN_SYNTHESIZE_GLYCEROL_CRYOPROTECTION, val); }
    @Override public boolean canTransportInjuredPheromonalStretcher() { return hasCapability(SpeciesCapability.CAN_TRANSPORT_INJURED_PHEROMONAL_STRETCHER); }
    public void setCanTransportInjuredPheromonalStretcher(boolean val) { setCapability(SpeciesCapability.CAN_TRANSPORT_INJURED_PHEROMONAL_STRETCHER, val); }
    @Override public boolean canRaidAbandonedWaxVaults() { return hasCapability(SpeciesCapability.CAN_RAID_ABANDONED_WAX_VAULTS); }
    public void setCanRaidAbandonedWaxVaults(boolean val) { setCapability(SpeciesCapability.CAN_RAID_ABANDONED_WAX_VAULTS, val); }
    @Override public boolean canPerformRitualMandibularWrestling() { return hasCapability(SpeciesCapability.CAN_PERFORM_RITUAL_MANDIBULAR_WRESTLING); }
    public void setCanPerformRitualMandibularWrestling(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_RITUAL_MANDIBULAR_WRESTLING, val); }
    @Override public boolean canPerformPulsedAirConvectiveVentilation() { return hasCapability(SpeciesCapability.CAN_PERFORM_PULSED_AIR_CONVECTIVE_VENTILATION); }
    public void setCanPerformPulsedAirConvectiveVentilation(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_PULSED_AIR_CONVECTIVE_VENTILATION, val); }
    @Override public boolean canCultivateStreptomycesAntibiotics() { return hasCapability(SpeciesCapability.CAN_CULTIVATE_STREPTOMYCES_ANTIBIOTICS); }
    public void setCanCultivateStreptomycesAntibiotics(boolean val) { setCapability(SpeciesCapability.CAN_CULTIVATE_STREPTOMYCES_ANTIBIOTICS, val); }
    @Override public boolean canNavigatePolarizedTwilightUV() { return hasCapability(SpeciesCapability.CAN_NAVIGATE_POLARIZED_TWILIGHT_UV); }
    public void setCanNavigatePolarizedTwilightUV(boolean val) { setCapability(SpeciesCapability.CAN_NAVIGATE_POLARIZED_TWILIGHT_UV, val); }
    @Override public boolean canSnapTrapMandiblesCatapult() { return hasCapability(SpeciesCapability.CAN_SNAP_TRAP_MANDIBLES_CATAPULT); }
    public void setCanSnapTrapMandiblesCatapult(boolean val) { setCapability(SpeciesCapability.CAN_SNAP_TRAP_MANDIBLES_CATAPULT, val); }
    @Override public boolean canPerformPedestrianSwarmBudding() { return hasCapability(SpeciesCapability.CAN_PERFORM_PEDESTRIAN_SWARM_BUDDING); }
    public void setCanPerformPedestrianSwarmBudding(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_PEDESTRIAN_SWARM_BUDDING, val); }
    @Override public boolean canTrophallaxisProtozoa() { return hasCapability(SpeciesCapability.CAN_TROPHALLAXIS_PROTOZOA); }
    public void setCanTrophallaxisProtozoa(boolean val) { setCapability(SpeciesCapability.CAN_TROPHALLAXIS_PROTOZOA, val); }
    @Override public boolean canSquirtNasuteChemical() { return hasCapability(SpeciesCapability.CAN_SQUIRT_NASUTE_CHEMICAL); }
    public void setCanSquirtNasuteChemical(boolean val) { setCapability(SpeciesCapability.CAN_SQUIRT_NASUTE_CHEMICAL, val); }
    @Override public boolean canMasticatePaperPulpCarton() { return hasCapability(SpeciesCapability.CAN_MASTICATE_PAPER_PULP_CARTON); }
    public void setCanMasticatePaperPulpCarton(boolean val) { setCapability(SpeciesCapability.CAN_MASTICATE_PAPER_PULP_CARTON, val); }
    @Override public boolean canHarvestLarvalSalivaDroplets() { return hasCapability(SpeciesCapability.CAN_HARVEST_LARVAL_SALIVA_DROPLETS); }
    public void setCanHarvestLarvalSalivaDroplets(boolean val) { setCapability(SpeciesCapability.CAN_HARVEST_LARVAL_SALIVA_DROPLETS, val); }
    @Override public boolean canApplyPedicelAntRepellent() { return hasCapability(SpeciesCapability.CAN_APPLY_PEDICEL_ANT_REPELLENT); }
    public void setCanApplyPedicelAntRepellent(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_PEDICEL_ANT_REPELLENT, val); }
    @Override public boolean canRecognizeFacialVisualPatterns() { return hasCapability(SpeciesCapability.CAN_RECOGNIZE_FACIAL_VISUAL_PATTERNS); }
    public void setCanRecognizeFacialVisualPatterns(boolean val) { setCapability(SpeciesCapability.CAN_RECOGNIZE_FACIAL_VISUAL_PATTERNS, val); }
    @Override public boolean canPerformBuzzPollination() { return hasCapability(SpeciesCapability.CAN_PERFORM_BUZZ_POLLINATION); }
    public void setCanPerformBuzzPollination(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_BUZZ_POLLINATION, val); }
    @Override public boolean canIncubateBroodAbdominalHeat() { return hasCapability(SpeciesCapability.CAN_INCUBATE_BROOD_ABDOMINAL_HEAT); }
    public void setCanIncubateBroodAbdominalHeat(boolean val) { setCapability(SpeciesCapability.CAN_INCUBATE_BROOD_ABDOMINAL_HEAT, val); }
    @Override public boolean canStabFrontalHornsAphid() { return hasCapability(SpeciesCapability.CAN_STAB_FRONTAL_HORNS_APHID); }
    public void setCanStabFrontalHornsAphid(boolean val) { setCapability(SpeciesCapability.CAN_STAB_FRONTAL_HORNS_APHID, val); }
    @Override public boolean canSqueezeGallIntrudersThrips() { return hasCapability(SpeciesCapability.CAN_SQUEEZE_GALL_INTRUDERS_THRIPS); }
    public void setCanSqueezeGallIntrudersThrips(boolean val) { setCapability(SpeciesCapability.CAN_SQUEEZE_GALL_INTRUDERS_THRIPS, val); }
    @Override public boolean canSnapClawAcousticShockwave() { return hasCapability(SpeciesCapability.CAN_SNAP_CLAW_ACOUSTIC_SHOCKWAVE); }
    public void setCanSnapClawAcousticShockwave(boolean val) { setCapability(SpeciesCapability.CAN_SNAP_CLAW_ACOUSTIC_SHOCKWAVE, val); }
    @Override public boolean canStridulatePassalidParentalCare() { return hasCapability(SpeciesCapability.CAN_STRIDULATE_PASSALID_PARENTAL_CARE); }
    public void setCanStridulatePassalidParentalCare(boolean val) { setCapability(SpeciesCapability.CAN_STRIDULATE_PASSALID_PARENTAL_CARE, val); }
    @Override public boolean canPerformPhysogastricPeristalsis() { return hasCapability(SpeciesCapability.CAN_PERFORM_PHYSOGASTRIC_PERISTALSIS); }
    public void setCanPerformPhysogastricPeristalsis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_PHYSOGASTRIC_PERISTALSIS, val); }
    @Override public boolean canOrientMagneticMound() { return hasCapability(SpeciesCapability.CAN_ORIENT_MAGNETIC_MOUND); }
    public void setCanOrientMagneticMound(boolean val) { setCapability(SpeciesCapability.CAN_ORIENT_MAGNETIC_MOUND, val); }
    @Override public boolean canEmitHornetGroupAlarmPheromone() { return hasCapability(SpeciesCapability.CAN_EMIT_HORNET_GROUP_ALARM_PHEROMONE); }
    public void setCanEmitHornetGroupAlarmPheromone(boolean val) { setCapability(SpeciesCapability.CAN_EMIT_HORNET_GROUP_ALARM_PHEROMONE, val); }
    @Override public boolean canWeaveStenogastrinePaperJelly() { return hasCapability(SpeciesCapability.CAN_WEAVE_STENOGASTRINE_PAPER_JELLY); }
    public void setCanWeaveStenogastrinePaperJelly(boolean val) { setCapability(SpeciesCapability.CAN_WEAVE_STENOGASTRINE_PAPER_JELLY, val); }
    @Override public boolean canInoculateFungalCombTermite() { return hasCapability(SpeciesCapability.CAN_INOCULATE_FUNGAL_COMB_TERMITE); }
    public void setCanInoculateFungalCombTermite(boolean val) { setCapability(SpeciesCapability.CAN_INOCULATE_FUNGAL_COMB_TERMITE, val); }
    @Override public boolean canDrumAbdomenWaspCellRim() { return hasCapability(SpeciesCapability.CAN_DRUM_ABDOMEN_WASP_CELL_RIM); }
    public void setCanDrumAbdomenWaspCellRim(boolean val) { setCapability(SpeciesCapability.CAN_DRUM_ABDOMEN_WASP_CELL_RIM, val); }
    @Override public boolean canConstructNectarWaxPots() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_NECTAR_WAX_POTS); }
    public void setCanConstructNectarWaxPots(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_NECTAR_WAX_POTS, val); }
    @Override public boolean canPerformMaternalShieldGuarding() { return hasCapability(SpeciesCapability.CAN_PERFORM_MATERNAL_SHIELD_GUARDING); }
    public void setCanPerformMaternalShieldGuarding(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_MATERNAL_SHIELD_GUARDING, val); }
    @Override public boolean canWeaveCommunalSpiderSilk() { return hasCapability(SpeciesCapability.CAN_WEAVE_COMMUNAL_SPIDER_SILK); }
    public void setCanWeaveCommunalSpiderSilk(boolean val) { setCapability(SpeciesCapability.CAN_WEAVE_COMMUNAL_SPIDER_SILK, val); }
    @Override public boolean canFormProcessionarySilkTrail() { return hasCapability(SpeciesCapability.CAN_FORM_PROCESSIONARY_SILK_TRAIL); }
    public void setCanFormProcessionarySilkTrail(boolean val) { setCapability(SpeciesCapability.CAN_FORM_PROCESSIONARY_SILK_TRAIL, val); }
    @Override public boolean canConstructClayVaultArches() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_CLAY_VAULT_ARCHES); }
    public void setCanConstructClayVaultArches(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_CLAY_VAULT_ARCHES, val); }
    @Override public boolean canDeliverStenogastrinePapFood() { return hasCapability(SpeciesCapability.CAN_DELIVER_STENOGASTRINE_PAP_FOOD); }
    public void setCanDeliverStenogastrinePapFood(boolean val) { setCapability(SpeciesCapability.CAN_DELIVER_STENOGASTRINE_PAP_FOOD, val); }
    @Override public boolean canPlasterFrassGalleryWalls() { return hasCapability(SpeciesCapability.CAN_PLASTER_FRASS_GALLERY_WALLS); }
    public void setCanPlasterFrassGalleryWalls(boolean val) { setCapability(SpeciesCapability.CAN_PLASTER_FRASS_GALLERY_WALLS, val); }
    @Override public boolean canLearnTrapliningFlightRoutes() { return hasCapability(SpeciesCapability.CAN_LEARN_TRAPLINING_FLIGHT_ROUTES); }
    public void setCanLearnTrapliningFlightRoutes(boolean val) { setCapability(SpeciesCapability.CAN_LEARN_TRAPLINING_FLIGHT_ROUTES, val); }
    @Override public boolean canCoolNestWaterRegurgitation() { return hasCapability(SpeciesCapability.CAN_COOL_NEST_WATER_REGURGITATION); }
    public void setCanCoolNestWaterRegurgitation(boolean val) { setCapability(SpeciesCapability.CAN_COOL_NEST_WATER_REGURGITATION, val); }
    @Override public boolean canEjectHoneydewSignalingDroplets() { return hasCapability(SpeciesCapability.CAN_EJECT_HONEYDEW_SIGNALING_DROPLETS); }
    public void setCanEjectHoneydewSignalingDroplets(boolean val) { setCapability(SpeciesCapability.CAN_EJECT_HONEYDEW_SIGNALING_DROPLETS, val); }
    @Override public boolean canSnapMandibleAcousticAlarm() { return hasCapability(SpeciesCapability.CAN_SNAP_MANDIBLE_ACOUSTIC_ALARM); }
    public void setCanSnapMandibleAcousticAlarm(boolean val) { setCapability(SpeciesCapability.CAN_SNAP_MANDIBLE_ACOUSTIC_ALARM, val); }
    @Override public boolean canPerformEggLickingGrooming() { return hasCapability(SpeciesCapability.CAN_PERFORM_EGG_LICKING_GROOMING); }
    public void setCanPerformEggLickingGrooming(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_EGG_LICKING_GROOMING, val); }
    @Override public boolean canConstructChaffGarbageDunes() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_CHAFF_GARBAGE_DUNES); }
    public void setCanConstructChaffGarbageDunes(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_CHAFF_GARBAGE_DUNES, val); }
    @Override public boolean canDrumAntennaeLarvalStimulation() { return hasCapability(SpeciesCapability.CAN_DRUM_ANTENNAE_LARVAL_STIMULATION); }
    public void setCanDrumAntennaeLarvalStimulation(boolean val) { setCapability(SpeciesCapability.CAN_DRUM_ANTENNAE_LARVAL_STIMULATION, val); }
    @Override public boolean canFormLeafPullingChains() { return hasCapability(SpeciesCapability.CAN_FORM_LEAF_PULLING_CHAINS); }
    public void setCanFormLeafPullingChains(boolean val) { setCapability(SpeciesCapability.CAN_FORM_LEAF_PULLING_CHAINS, val); }
    @Override public boolean canApplySalivaryCementMoistureSeal() { return hasCapability(SpeciesCapability.CAN_APPLY_SALIVARY_CEMENT_MOISTURE_SEAL); }
    public void setCanApplySalivaryCementMoistureSeal(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_SALIVARY_CEMENT_MOISTURE_SEAL, val); }
    @Override public boolean canForageSubZeroBumblebee() { return hasCapability(SpeciesCapability.CAN_FORAGE_SUB_ZERO_BUMBLEBEE); }
    public void setCanForageSubZeroBumblebee(boolean val) { setCapability(SpeciesCapability.CAN_FORAGE_SUB_ZERO_BUMBLEBEE, val); }
    @Override public boolean canRepairGallSubstratalSecretion() { return hasCapability(SpeciesCapability.CAN_REPAIR_GALL_SUBSTRATAL_SECRETION); }
    public void setCanRepairGallSubstratalSecretion(boolean val) { setCapability(SpeciesCapability.CAN_REPAIR_GALL_SUBSTRATAL_SECRETION, val); }
    @Override public boolean canTrophallaxisPassalidWoodFrass() { return hasCapability(SpeciesCapability.CAN_TROPHALLAXIS_PASSALID_WOOD_FRASS); }
    public void setCanTrophallaxisPassalidWoodFrass(boolean val) { setCapability(SpeciesCapability.CAN_TROPHALLAXIS_PASSALID_WOOD_FRASS, val); }
    @Override public boolean canPerformCrecheRegurgitationSpider() { return hasCapability(SpeciesCapability.CAN_PERFORM_CRECHE_REGURGITATION_SPIDER); }
    public void setCanPerformCrecheRegurgitationSpider(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_CRECHE_REGURGITATION_SPIDER, val); }
    @Override public boolean canBlockRoyalChamberSentry() { return hasCapability(SpeciesCapability.CAN_BLOCK_ROYAL_CHAMBER_SENTRY); }
    public void setCanBlockRoyalChamberSentry(boolean val) { setCapability(SpeciesCapability.CAN_BLOCK_ROYAL_CHAMBER_SENTRY, val); }
    @Override public boolean canEmitParentBugAlarmGathering() { return hasCapability(SpeciesCapability.CAN_EMIT_PARENT_BUG_ALARM_GATHERING); }
    public void setCanEmitParentBugAlarmGathering(boolean val) { setCapability(SpeciesCapability.CAN_EMIT_PARENT_BUG_ALARM_GATHERING, val); }
    @Override public boolean canApplyBeeBreadHydrophobicCoating() { return hasCapability(SpeciesCapability.CAN_APPLY_BEE_BREAD_HYDROPHOBIC_COATING); }
    public void setCanApplyBeeBreadHydrophobicCoating(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_BEE_BREAD_HYDROPHOBIC_COATING, val); }
    @Override public boolean canBindParasitesWithSilk() { return hasCapability(SpeciesCapability.CAN_BIND_PARASITES_WITH_SILK); }
    public void setCanBindParasitesWithSilk(boolean val) { setCapability(SpeciesCapability.CAN_BIND_PARASITES_WITH_SILK, val); }
    @Override public boolean canEmitSubstrateObstacleVibrato() { return hasCapability(SpeciesCapability.CAN_EMIT_SUBSTRATE_OBSTACLE_VIBRATO); }
    public void setCanEmitSubstrateObstacleVibrato(boolean val) { setCapability(SpeciesCapability.CAN_EMIT_SUBSTRATE_OBSTACLE_VIBRATO, val); }
    @Override public boolean canPerformFormicAcidBathGrooming() { return hasCapability(SpeciesCapability.CAN_PERFORM_FORMIC_ACID_BATH_GROOMING); }
    public void setCanPerformFormicAcidBathGrooming(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_FORMIC_ACID_BATH_GROOMING, val); }
    @Override public boolean canExcavateVerticalDrainageShafts() { return hasCapability(SpeciesCapability.CAN_EXCAVATE_VERTICAL_DRAINAGE_SHAFTS); }
    public void setCanExcavateVerticalDrainageShafts(boolean val) { setCapability(SpeciesCapability.CAN_EXCAVATE_VERTICAL_DRAINAGE_SHAFTS, val); }
    @Override public boolean canIngestPhenolicResinMedication() { return hasCapability(SpeciesCapability.CAN_INGEST_PHENOLIC_RESIN_MEDICATION); }
    public void setCanIngestPhenolicResinMedication(boolean val) { setCapability(SpeciesCapability.CAN_INGEST_PHENOLIC_RESIN_MEDICATION, val); }
    @Override public boolean canConstructSphagnumMoistureDomes() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_SPHAGNUM_MOISTURE_DOMES); }
    public void setCanConstructSphagnumMoistureDomes(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_SPHAGNUM_MOISTURE_DOMES, val); }
    @Override public boolean canMarkParasitizedCadaverRepellent() { return hasCapability(SpeciesCapability.CAN_MARK_PARASITIZED_CADAVER_REPELLENT); }
    public void setCanMarkParasitizedCadaverRepellent(boolean val) { setCapability(SpeciesCapability.CAN_MARK_PARASITIZED_CADAVER_REPELLENT, val); }
    @Override public boolean canDrumNuptialFlightSynchronization() { return hasCapability(SpeciesCapability.CAN_DRUM_NUPTIAL_FLIGHT_SYNCHRONIZATION); }
    public void setCanDrumNuptialFlightSynchronization(boolean val) { setCapability(SpeciesCapability.CAN_DRUM_NUPTIAL_FLIGHT_SYNCHRONIZATION, val); }
    @Override public boolean canHarvestCuticularWaterCondensation() { return hasCapability(SpeciesCapability.CAN_HARVEST_CUTICULAR_WATER_CONDENSATION); }
    public void setCanHarvestCuticularWaterCondensation(boolean val) { setCapability(SpeciesCapability.CAN_HARVEST_CUTICULAR_WATER_CONDENSATION, val); }
    @Override public boolean canStridulateLarvalHungerChirp() { return hasCapability(SpeciesCapability.CAN_STRIDULATE_LARVAL_HUNGER_CHIRP); }
    public void setCanStridulateLarvalHungerChirp(boolean val) { setCapability(SpeciesCapability.CAN_STRIDULATE_LARVAL_HUNGER_CHIRP, val); }
    @Override public boolean canConstructThermalChimneyFlues() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_THERMAL_CHIMNEY_FLUES); }
    public void setCanConstructThermalChimneyFlues(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_THERMAL_CHIMNEY_FLUES, val); }
    @Override public boolean canDepositLarvalFoodSalivaDrop() { return hasCapability(SpeciesCapability.CAN_DEPOSIT_LARVAL_FOOD_SALIVA_DROP); }
    public void setCanDepositLarvalFoodSalivaDrop(boolean val) { setCapability(SpeciesCapability.CAN_DEPOSIT_LARVAL_FOOD_SALIVA_DROP, val); }
    @Override public boolean canApplyEggMassMucilageEnvelope() { return hasCapability(SpeciesCapability.CAN_APPLY_EGG_MASS_MUCILAGE_ENVELOPE); }
    public void setCanApplyEggMassMucilageEnvelope(boolean val) { setCapability(SpeciesCapability.CAN_APPLY_EGG_MASS_MUCILAGE_ENVELOPE, val); }
    @Override public boolean canWeaveSilkPavilionAphidShelter() { return hasCapability(SpeciesCapability.CAN_WEAVE_SILK_PAVILION_APHID_SHELTER); }
    public void setCanWeaveSilkPavilionAphidShelter(boolean val) { setCapability(SpeciesCapability.CAN_WEAVE_SILK_PAVILION_APHID_SHELTER, val); }
    @Override public boolean canFormHotBallThermalDefense() { return hasCapability(SpeciesCapability.CAN_FORM_HOT_BALL_THERMAL_DEFENSE); }
    public void setCanFormHotBallThermalDefense(boolean val) { setCapability(SpeciesCapability.CAN_FORM_HOT_BALL_THERMAL_DEFENSE, val); }
    @Override public boolean canPerformFontanelleAutothysis() { return hasCapability(SpeciesCapability.CAN_PERFORM_FONTANELLE_AUTOTHYSIS); }
    public void setCanPerformFontanelleAutothysis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_FONTANELLE_AUTOTHYSIS, val); }
    @Override public boolean canSensePreySignalWireTripping() { return hasCapability(SpeciesCapability.CAN_SENSE_PREY_SIGNAL_WIRE_TRIPPING); }
    public void setCanSensePreySignalWireTripping(boolean val) { setCapability(SpeciesCapability.CAN_SENSE_PREY_SIGNAL_WIRE_TRIPPING, val); }
    @Override public boolean canMutilateSeedRadicles() { return hasCapability(SpeciesCapability.CAN_MUTILATE_SEED_RADICLES); }
    public void setCanMutilateSeedRadicles(boolean val) { setCapability(SpeciesCapability.CAN_MUTILATE_SEED_RADICLES, val); }
    @Override public boolean canBiteNectarTheftHoles() { return hasCapability(SpeciesCapability.CAN_BITE_NECTAR_THEFT_HOLES); }
    public void setCanBiteNectarTheftHoles(boolean val) { setCapability(SpeciesCapability.CAN_BITE_NECTAR_THEFT_HOLES, val); }
    @Override public boolean canSowFungalSporeCombs() { return hasCapability(SpeciesCapability.CAN_SOW_FUNGAL_SPORE_COMBS); }
    public void setCanSowFungalSporeCombs(boolean val) { setCapability(SpeciesCapability.CAN_SOW_FUNGAL_SPORE_COMBS, val); }
    @Override public boolean canHarnessLarvalSilkCocoon() { return hasCapability(SpeciesCapability.CAN_HARNESS_LARVAL_SILK_COCOON); }
    public void setCanHarnessLarvalSilkCocoon(boolean val) { setCapability(SpeciesCapability.CAN_HARNESS_LARVAL_SILK_COCOON, val); }
    @Override public boolean canFormBiomechanicalBivouac() { return hasCapability(SpeciesCapability.CAN_FORM_BIOMECHANICAL_BIVOUAC); }
    public void setCanFormBiomechanicalBivouac(boolean val) { setCapability(SpeciesCapability.CAN_FORM_BIOMECHANICAL_BIVOUAC, val); }
    @Override public boolean canPerformBuzzPollinationSonication() { return hasCapability(SpeciesCapability.CAN_PERFORM_BUZZ_POLLINATION_SONICATION); }
    public void setCanPerformBuzzPollinationSonication(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_BUZZ_POLLINATION_SONICATION, val); }
    @Override public boolean canRegurgitateEarwigMaternalFood() { return hasCapability(SpeciesCapability.CAN_REGURGITATE_EARWIG_MATERNAL_FOOD); }
    public void setCanRegurgitateEarwigMaternalFood(boolean val) { setCapability(SpeciesCapability.CAN_REGURGITATE_EARWIG_MATERNAL_FOOD, val); }
    @Override public boolean canRecognizeWaspFacialPatterns() { return hasCapability(SpeciesCapability.CAN_RECOGNIZE_WASP_FACIAL_PATTERNS); }
    public void setCanRecognizeWaspFacialPatterns(boolean val) { setCapability(SpeciesCapability.CAN_RECOGNIZE_WASP_FACIAL_PATTERNS, val); }
    @Override public boolean canFireShrimpAcousticCannon() { return hasCapability(SpeciesCapability.CAN_FIRE_SHRIMP_ACOUSTIC_CANNON); }
    public void setCanFireShrimpAcousticCannon(boolean val) { setCapability(SpeciesCapability.CAN_FIRE_SHRIMP_ACOUSTIC_CANNON, val); }
    @Override public boolean canDuetPassalidSubstrateVibration() { return hasCapability(SpeciesCapability.CAN_DUET_PASSALID_SUBSTRATE_VIBRATION); }
    public void setCanDuetPassalidSubstrateVibration(boolean val) { setCapability(SpeciesCapability.CAN_DUET_PASSALID_SUBSTRATE_VIBRATION, val); }
    @Override public boolean canTurnGranarySeedsAeration() { return hasCapability(SpeciesCapability.CAN_TURN_GRANARY_SEEDS_AERATION); }
    public void setCanTurnGranarySeedsAeration(boolean val) { setCapability(SpeciesCapability.CAN_TURN_GRANARY_SEEDS_AERATION, val); }
    @Override public boolean canEncodeWaggleDanceSunCompass() { return hasCapability(SpeciesCapability.CAN_ENCODE_WAGGLE_DANCE_SUN_COMPASS); }
    public void setCanEncodeWaggleDanceSunCompass(boolean val) { setCapability(SpeciesCapability.CAN_ENCODE_WAGGLE_DANCE_SUN_COMPASS, val); }
    @Override public boolean canDigSubterraneanClayAqueducts() { return hasCapability(SpeciesCapability.CAN_DIG_SUBTERRANEAN_CLAY_AQUEDUCTS); }
    public void setCanDigSubterraneanClayAqueducts(boolean val) { setCapability(SpeciesCapability.CAN_DIG_SUBTERRANEAN_CLAY_AQUEDUCTS, val); }
    @Override public boolean canFireFormicAcidArtilleryJet() { return hasCapability(SpeciesCapability.CAN_FIRE_FORMIC_ACID_ARTILLERY_JET); }
    public void setCanFireFormicAcidArtilleryJet(boolean val) { setCapability(SpeciesCapability.CAN_FIRE_FORMIC_ACID_ARTILLERY_JET, val); }
    @Override public boolean canEjectGarbageChuteRefuse() { return hasCapability(SpeciesCapability.CAN_EJECT_GARBAGE_CHUTE_REFUSE); }
    public void setCanEjectGarbageChuteRefuse(boolean val) { setCapability(SpeciesCapability.CAN_EJECT_GARBAGE_CHUTE_REFUSE, val); }
    @Override public boolean canFanWingsForBroodThermoregulation() { return hasCapability(SpeciesCapability.CAN_FAN_WINGS_FOR_BROOD_THERMOREGULATION); }
    public void setCanFanWingsForBroodThermoregulation(boolean val) { setCapability(SpeciesCapability.CAN_FAN_WINGS_FOR_BROOD_THERMOREGULATION, val); }
    @Override public boolean canPlugGallWithChitinousTube() { return hasCapability(SpeciesCapability.CAN_PLUG_GALL_WITH_CHITINOUS_TUBE); }
    public void setCanPlugGallWithChitinousTube(boolean val) { setCapability(SpeciesCapability.CAN_PLUG_GALL_WITH_CHITINOUS_TUBE, val); }
    @Override public boolean canCoatWaspPedicelAntRepellent() { return hasCapability(SpeciesCapability.CAN_COAT_WASP_PEDICEL_ANT_REPELLENT); }
    public void setCanCoatWaspPedicelAntRepellent(boolean val) { setCapability(SpeciesCapability.CAN_COAT_WASP_PEDICEL_ANT_REPELLENT, val); }
    @Override public boolean canSquirtNasuteViscousResin() { return hasCapability(SpeciesCapability.CAN_SQUIRT_NASUTE_VISCOUS_RESIN); }
    public void setCanSquirtNasuteViscousResin(boolean val) { setCapability(SpeciesCapability.CAN_SQUIRT_NASUTE_VISCOUS_RESIN, val); }
    @Override public boolean canSqueezeIntrudersWithForelegs() { return hasCapability(SpeciesCapability.CAN_SQUEEZE_INTRUDERS_WITH_FORELEGS); }
    public void setCanSqueezeIntrudersWithForelegs(boolean val) { setCapability(SpeciesCapability.CAN_SQUEEZE_INTRUDERS_WITH_FORELEGS, val); }
    @Override public boolean canShieldEggsFromParasitoidWasps() { return hasCapability(SpeciesCapability.CAN_SHIELD_EGGS_FROM_PARASITOID_WASPS); }
    public void setCanShieldEggsFromParasitoidWasps(boolean val) { setCapability(SpeciesCapability.CAN_SHIELD_EGGS_FROM_PARASITOID_WASPS, val); }
    @Override public boolean canPlasterWoodWallGallery() { return hasCapability(SpeciesCapability.CAN_PLASTER_WOOD_WALL_GALLERY); }
    public void setCanPlasterWoodWallGallery(boolean val) { setCapability(SpeciesCapability.CAN_PLASTER_WOOD_WALL_GALLERY, val); }
    @Override public boolean canShearLeafCrescentMandible() { return hasCapability(SpeciesCapability.CAN_SHEAR_LEAF_CRESCENT_MANDIBLE); }
    public void setCanShearLeafCrescentMandible(boolean val) { setCapability(SpeciesCapability.CAN_SHEAR_LEAF_CRESCENT_MANDIBLE, val); }
    @Override public boolean canShieldSwarmCoreHeat() { return hasCapability(SpeciesCapability.CAN_SHIELD_SWARM_CORE_HEAT); }
    public void setCanShieldSwarmCoreHeat(boolean val) { setCapability(SpeciesCapability.CAN_SHIELD_SWARM_CORE_HEAT, val); }
    @Override public boolean canPerformQueenPhysogastricPeristalsis() { return hasCapability(SpeciesCapability.CAN_PERFORM_QUEEN_PHYSOGASTRIC_PERISTALSIS); }
    public void setCanPerformQueenPhysogastricPeristalsis(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_QUEEN_PHYSOGASTRIC_PERISTALSIS, val); }
    @Override public boolean canWeaveSocialSilkHammock() { return hasCapability(SpeciesCapability.CAN_WEAVE_SOCIAL_SILK_HAMMOCK); }
    public void setCanWeaveSocialSilkHammock(boolean val) { setCapability(SpeciesCapability.CAN_WEAVE_SOCIAL_SILK_HAMMOCK, val); }
    @Override public boolean canPackCorbiculaPollenBaskets() { return hasCapability(SpeciesCapability.CAN_PACK_CORBICULA_POLLEN_BASKETS); }
    public void setCanPackCorbiculaPollenBaskets(boolean val) { setCapability(SpeciesCapability.CAN_PACK_CORBICULA_POLLEN_BASKETS, val); }
    @Override public boolean canScrapeWoodPulpCarton() { return hasCapability(SpeciesCapability.CAN_SCRAPE_WOOD_PULP_CARTON); }
    public void setCanScrapeWoodPulpCarton(boolean val) { setCapability(SpeciesCapability.CAN_SCRAPE_WOOD_PULP_CARTON, val); }
    @Override public boolean canLayTrophicNourishmentEggs() { return hasCapability(SpeciesCapability.CAN_LAY_TROPHIC_NOURISHMENT_EGGS); }
    public void setCanLayTrophicNourishmentEggs(boolean val) { setCapability(SpeciesCapability.CAN_LAY_TROPHIC_NOURISHMENT_EGGS, val); }
    @Override public boolean canNavigatePolarizedLightCompass() { return hasCapability(SpeciesCapability.CAN_NAVIGATE_POLARIZED_LIGHT_COMPASS); }
    public void setCanNavigatePolarizedLightCompass(boolean val) { setCapability(SpeciesCapability.CAN_NAVIGATE_POLARIZED_LIGHT_COMPASS, val); }
    @Override public boolean canBuryFungalWasteInGallery() { return hasCapability(SpeciesCapability.CAN_BURY_FUNGAL_WASTE_IN_GALLERY); }
    public void setCanBuryFungalWasteInGallery(boolean val) { setCapability(SpeciesCapability.CAN_BURY_FUNGAL_WASTE_IN_GALLERY, val); }
    @Override public boolean canChewSeedHuskBreadPulp() { return hasCapability(SpeciesCapability.CAN_CHEW_SEED_HUSK_BREAD_PULP); }
    public void setCanChewSeedHuskBreadPulp(boolean val) { setCapability(SpeciesCapability.CAN_CHEW_SEED_HUSK_BREAD_PULP, val); }
    @Override public boolean canWrapPreyInCommunalSilk() { return hasCapability(SpeciesCapability.CAN_WRAP_PREY_IN_COMMUNAL_SILK); }
    public void setCanWrapPreyInCommunalSilk(boolean val) { setCapability(SpeciesCapability.CAN_WRAP_PREY_IN_COMMUNAL_SILK, val); }
    @Override public boolean canSealNestGapsWithPropolis() { return hasCapability(SpeciesCapability.CAN_SEAL_NEST_GAPS_WITH_PROPOLIS); }
    public void setCanSealNestGapsWithPropolis(boolean val) { setCapability(SpeciesCapability.CAN_SEAL_NEST_GAPS_WITH_PROPOLIS, val); }
    @Override public boolean canSynchronizeSoldierAlarmDrumming() { return hasCapability(SpeciesCapability.CAN_SYNCHRONIZE_SOLDIER_ALARM_DRUMMING); }
    public void setCanSynchronizeSoldierAlarmDrumming(boolean val) { setCapability(SpeciesCapability.CAN_SYNCHRONIZE_SOLDIER_ALARM_DRUMMING, val); }
    @Override public boolean canPerformDominanceMounting() { return hasCapability(SpeciesCapability.CAN_PERFORM_DOMINANCE_MOUNTING); }
    public void setCanPerformDominanceMounting(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_DOMINANCE_MOUNTING, val); }
    @Override public boolean canLapNectarTongueExtension() { return hasCapability(SpeciesCapability.CAN_LAP_NECTAR_TONGUE_EXTENSION); }
    public void setCanLapNectarTongueExtension(boolean val) { setCapability(SpeciesCapability.CAN_LAP_NECTAR_TONGUE_EXTENSION, val); }
    @Override public boolean canSecreteGallClosingFluid() { return hasCapability(SpeciesCapability.CAN_SECRETE_GALL_CLOSING_FLUID); }
    public void setCanSecreteGallClosingFluid(boolean val) { setCapability(SpeciesCapability.CAN_SECRETE_GALL_CLOSING_FLUID, val); }
    @Override public boolean canGroomNymphCuticularSurface() { return hasCapability(SpeciesCapability.CAN_GROOM_NYMPH_CUTICULAR_SURFACE); }
    public void setCanGroomNymphCuticularSurface(boolean val) { setCapability(SpeciesCapability.CAN_GROOM_NYMPH_CUTICULAR_SURFACE, val); }
    @Override public boolean canExcavateGardenWasteChambers() { return hasCapability(SpeciesCapability.CAN_EXCAVATE_GARDEN_WASTE_CHAMBERS); }
    public void setCanExcavateGardenWasteChambers(boolean val) { setCapability(SpeciesCapability.CAN_EXCAVATE_GARDEN_WASTE_CHAMBERS, val); }
    @Override public boolean canExchangeRoyalPairGrooming() { return hasCapability(SpeciesCapability.CAN_EXCHANGE_ROYAL_PAIR_GROOMING); }
    public void setCanExchangeRoyalPairGrooming(boolean val) { setCapability(SpeciesCapability.CAN_EXCHANGE_ROYAL_PAIR_GROOMING, val); }
    @Override public boolean canTriggerUniversalEmergencyEvacuation() { return hasCapability(SpeciesCapability.CAN_TRIGGER_UNIVERSAL_EMERGENCY_EVACUATION); }
    public void setCanTriggerUniversalEmergencyEvacuation(boolean val) { setCapability(SpeciesCapability.CAN_TRIGGER_UNIVERSAL_EMERGENCY_EVACUATION, val); }
    @Override public boolean canStoreNectarAsHoneypotReplete() { return hasCapability(SpeciesCapability.CAN_STORE_NECTAR_AS_HONEYPOT_REPLETE); }
    public void setCanStoreNectarAsHoneypotReplete(boolean val) { setCapability(SpeciesCapability.CAN_STORE_NECTAR_AS_HONEYPOT_REPLETE, val); }
    @Override public boolean canFormFloatingAntRaft() { return hasCapability(SpeciesCapability.CAN_FORM_FLOATING_ANT_RAFT); }
    public void setCanFormFloatingAntRaft(boolean val) { setCapability(SpeciesCapability.CAN_FORM_FLOATING_ANT_RAFT, val); }
    @Override public boolean canConstructMudResinEntranceFunnel() { return hasCapability(SpeciesCapability.CAN_CONSTRUCT_MUD_RESIN_ENTRANCE_FUNNEL); }
    public void setCanConstructMudResinEntranceFunnel(boolean val) { setCapability(SpeciesCapability.CAN_CONSTRUCT_MUD_RESIN_ENTRANCE_FUNNEL, val); }
    @Override public boolean canExcavateHibernationBurrow() { return hasCapability(SpeciesCapability.CAN_EXCAVATE_HIBERNATION_BURROW); }
    public void setCanExcavateHibernationBurrow(boolean val) { setCapability(SpeciesCapability.CAN_EXCAVATE_HIBERNATION_BURROW, val); }
    @Override public boolean canInoculateLeafPulpEnzymes() { return hasCapability(SpeciesCapability.CAN_INOCULATE_LEAF_PULP_ENZYMES); }
    public void setCanInoculateLeafPulpEnzymes(boolean val) { setCapability(SpeciesCapability.CAN_INOCULATE_LEAF_PULP_ENZYMES, val); }
    @Override public boolean canPerformGamergateDominanceTournament() { return hasCapability(SpeciesCapability.CAN_PERFORM_GAMERGATE_DOMINANCE_TOURNAMENT); }
    public void setCanPerformGamergateDominanceTournament(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_GAMERGATE_DOMINANCE_TOURNAMENT, val); }
    @Override public boolean canFeedOnLarvalHemolymphDracula() { return hasCapability(SpeciesCapability.CAN_FEED_ON_LARVAL_HEMOLYMPH_DRACULA); }
    public void setCanFeedOnLarvalHemolymphDracula(boolean val) { setCapability(SpeciesCapability.CAN_FEED_ON_LARVAL_HEMOLYMPH_DRACULA, val); }
    @Override public boolean canFormTarsalFrictionBridge() { return hasCapability(SpeciesCapability.CAN_FORM_TARSAL_FRICTION_BRIDGE); }
    public void setCanFormTarsalFrictionBridge(boolean val) { setCapability(SpeciesCapability.CAN_FORM_TARSAL_FRICTION_BRIDGE, val); }
    @Override public boolean canTransportWaterInMandibleDroplet() { return hasCapability(SpeciesCapability.CAN_TRANSPORT_WATER_IN_MANDIBLE_DROPLET); }
    public void setCanTransportWaterInMandibleDroplet(boolean val) { setCapability(SpeciesCapability.CAN_TRANSPORT_WATER_IN_MANDIBLE_DROPLET, val); }
    @Override public boolean canStiltWalkThermalRegim() { return hasCapability(SpeciesCapability.CAN_STILT_WALK_THERMAL_REGIM); }
    public void setCanStiltWalkThermalRegim(boolean val) { setCapability(SpeciesCapability.CAN_STILT_WALK_THERMAL_REGIM, val); }
    @Override public boolean canPerformAntiPredatorShimmeringWave() { return hasCapability(SpeciesCapability.CAN_PERFORM_ANTI_PREDATOR_SHIMMERING_WAVE); }
    public void setCanPerformAntiPredatorShimmeringWave(boolean val) { setCapability(SpeciesCapability.CAN_PERFORM_ANTI_PREDATOR_SHIMMERING_WAVE, val); }
    @Override public boolean canDouseNestWaterCooling() { return hasCapability(SpeciesCapability.CAN_DOUSE_NEST_WATER_COOLING); }
    public void setCanDouseNestWaterCooling(boolean val) { setCapability(SpeciesCapability.CAN_DOUSE_NEST_WATER_COOLING, val); }
    @Override public boolean canAerateFungalCombChambers() { return hasCapability(SpeciesCapability.CAN_AERATE_FUNGAL_COMB_CHAMBERS); }
    public void setCanAerateFungalCombChambers(boolean val) { setCapability(SpeciesCapability.CAN_AERATE_FUNGAL_COMB_CHAMBERS, val); }
    @Override public boolean canFeedLarvaeExuviaRecycling() { return hasCapability(SpeciesCapability.CAN_FEED_LARVAE_EXUVIA_RECYCLING); }
    public void setCanFeedLarvaeExuviaRecycling(boolean val) { setCapability(SpeciesCapability.CAN_FEED_LARVAE_EXUVIA_RECYCLING, val); }
    @Override public boolean canGroomLeafPulpParasitesMinim() { return hasCapability(SpeciesCapability.CAN_GROOM_LEAF_PULP_PARASITES_MINIM); }
    public void setCanGroomLeafPulpParasitesMinim(boolean val) { setCapability(SpeciesCapability.CAN_GROOM_LEAF_PULP_PARASITES_MINIM, val); }
    @Override public boolean canCamouflageWebWithPlantDebris() { return hasCapability(SpeciesCapability.CAN_CAMOUFLAGE_WEB_WITH_PLANT_DEBRIS); }
    public void setCanCamouflageWebWithPlantDebris(boolean val) { setCapability(SpeciesCapability.CAN_CAMOUFLAGE_WEB_WITH_PLANT_DEBRIS, val); }
    @Override public boolean canCockGasterFormicAcidRepellent() { return hasCapability(SpeciesCapability.CAN_COCK_GASTER_FORMIC_ACID_REPELLENT); }
    public void setCanCockGasterFormicAcidRepellent(boolean val) { setCapability(SpeciesCapability.CAN_COCK_GASTER_FORMIC_ACID_REPELLENT, val); }
    @Override public boolean canMilkAphidHoneydewStroking() { return hasCapability(SpeciesCapability.CAN_MILK_APHID_HONEYDEW_STROKING); }
    public void setCanMilkAphidHoneydewStroking(boolean val) { setCapability(SpeciesCapability.CAN_MILK_APHID_HONEYDEW_STROKING, val); }
    @Override public boolean canClusterSolarHeatCollector() { return hasCapability(SpeciesCapability.CAN_CLUSTER_SOLAR_HEAT_COLLECTOR); }
    public void setCanClusterSolarHeatCollector(boolean val) { setCapability(SpeciesCapability.CAN_CLUSTER_SOLAR_HEAT_COLLECTOR, val); }
    @Override public boolean canSerializeGlobalEthologicalBitSet() { return hasCapability(SpeciesCapability.CAN_SERIALIZE_GLOBAL_ETHOLOGICAL_BIT_SET); }
    public void setCanSerializeGlobalEthologicalBitSet(boolean val) { setCapability(SpeciesCapability.CAN_SERIALIZE_GLOBAL_ETHOLOGICAL_BIT_SET, val); }

    // -- Academic Ethological & Biological Aliases (Academic Rigor & Scientific Nomenclature) --
    @Override public boolean canPerformLarvalHemolymphophily() { return canFeedOnLarvalHemolymphDracula(); }
    public void setCanPerformLarvalHemolymphophily(boolean val) { setCanFeedOnLarvalHemolymphDracula(val); }
    @Override public boolean canPerformEclosionVibratoryStimulation() { return canDanceVibratoHatchingEnthusiasm(); }
    public void setCanPerformEclosionVibratoryStimulation(boolean val) { setCanDanceVibratoHatchingEnthusiasm(val); }
    @Override public boolean canPerformSubharmonicSentinelStridulation() { return canPerformGuardShiftVibrationalWhisper(); }
    public void setCanPerformSubharmonicSentinelStridulation(boolean val) { setCanPerformGuardShiftVibrationalWhisper(val); }
    @Override public boolean canExtendProboscisForNectar() { return canLapNectarTongueExtension(); }
    public void setCanExtendProboscisForNectar(boolean val) { setCanLapNectarTongueExtension(val); }
    @Override public boolean canSealCellsWithOpercula() { return canPlugHoneyStoresBricks(); }
    public void setCanSealCellsWithOpercula(boolean val) { setCanPlugHoneyStoresBricks(val); }
    @Override public boolean canConstructMiddenRefusePiles() { return canConstructChaffGarbageDunes(); }
    public void setCanConstructMiddenRefusePiles(boolean val) { setCanConstructChaffGarbageDunes(val); }
    @Override public boolean canSecreteAbdominalGelSupport() { return canWeaveStenogastrinePaperJelly(); }
    public void setCanSecreteAbdominalGelSupport(boolean val) { setCanWeaveStenogastrinePaperJelly(val); }
    @Override public boolean canDeliverSalivaryLarvalPap() { return canDeliverStenogastrinePapFood(); }

    @Override
    public BitSet getCapabilitiesBitSet() {
        return capabilitiesBitSet;
    }
}
