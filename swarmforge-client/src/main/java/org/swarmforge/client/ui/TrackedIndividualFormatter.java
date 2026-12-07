/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.domain.LifeStage;
import org.swarmforge.core.domain.CarriedItem;

import org.swarmforge.client.util.I18nManager;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Predator;
import org.swarmforge.core.simulation.TunnelNetwork;

import java.util.Locale;

/**
 * Utility formatter providing localized and formatted representations for tracked entities,
 * biological castes, life stages, jobs, chambers, and predators.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class TrackedIndividualFormatter {

    private TrackedIndividualFormatter() {
        // Utility class
    }

    private static String localizedOrFallback(I18nManager i18n, String key, String fallback) {
        String val = i18n.get(key);
        if (val == null || val.isBlank() || val.equals(key) || (val.startsWith("!") && val.endsWith("!"))) {
            return fallback;
        }
        return val;
    }

    public static String formatCaste(Caste caste) {
        if (caste == null) return "N/A";
        I18nManager i18n = I18nManager.getInstance();
        return switch (caste) {
            case QUEEN -> localizedOrFallback(i18n, "legend.caste.queen", "👑 Reine (Gyne)");
            case WORKER -> localizedOrFallback(i18n, "legend.caste.worker", "🐜 Ouvrière");
            case SOLDIER -> localizedOrFallback(i18n, "legend.caste.soldier", "🛡️ Soldat / Major");
            case NURSE -> localizedOrFallback(i18n, "god.caste.nurse", "🍼 Nourrice");
            case FORAGER -> localizedOrFallback(i18n, "god.caste.forager", "🌿 Fourrageuse");
            case MALE -> localizedOrFallback(i18n, "legend.caste.drone", "🪽 Mâle / Drone");
            default -> caste.name();
        };
    }

    public static String formatLifeStage(LifeStage stage) {
        if (stage == null) return "Adulte";
        I18nManager i18n = I18nManager.getInstance();
        return switch (stage) {
            case EGG -> localizedOrFallback(i18n, "god.caste.egg", "🥚 Œuf");
            case LARVA -> localizedOrFallback(i18n, "god.caste.larva", "🐛 Larve");
            case PUPA -> localizedOrFallback(i18n, "god.caste.pupa", "🥥 Nymphe / Cocon");
            case ADULT -> localizedOrFallback(i18n, "species.tab.adult", "🐜 Adulte Imago");
            default -> stage.name();
        };
    }

    public static String formatJob(Job job) {
        if (job == null || job == Job.NONE) return "Généraliste";
        I18nManager i18n = I18nManager.getInstance();
        return switch (job) {
            case NURSE -> localizedOrFallback(i18n, "job.nurse", "🍼 Soins au couvain (Nourrice)");
            case BUILDER -> localizedOrFallback(i18n, "job.builder", "🧱 Construction & Galerie");
            case FORAGER -> localizedOrFallback(i18n, "job.forager", "🌿 Récolte & Fourrageage");
            case GUARD -> localizedOrFallback(i18n, "job.guard", "🛡️ Garde & Sécurité");
            case UNDERTAKER -> localizedOrFallback(i18n, "job.undertaker", "🧹 Éboueuse & Hygiène");
            case DANCING -> localizedOrFallback(i18n, "job.dancing", "💃 Danse frétillante");
            case IDLE -> localizedOrFallback(i18n, "job.idle", "💤 Repos / Inactive");
            default -> job.name();
        };
    }

    public static String formatCarriedItem(CarriedItem item) {
        if (item == null || item == CarriedItem.NONE) {
            return localizedOrFallback(I18nManager.getInstance(), "tracked_ant.cargo_none", "Rien (Vide)");
        }
        I18nManager i18n = I18nManager.getInstance();
        return switch (item) {
            case FOOD -> localizedOrFallback(i18n, "resource.food", "🥩 Nourriture / Protéines");
            case WATER -> localizedOrFallback(i18n, "resource.water", "💧 Gouttelette d'Eau");
            case EARTH -> localizedOrFallback(i18n, "resource.earth", "🪨 Granule de Terre");
            case BROOD -> localizedOrFallback(i18n, "resource.brood", "🥚 Couvain / Larve");
            case DEAD_ANT -> localizedOrFallback(i18n, "resource.dead_ant", "💀 Cadavre / Déchet");
            default -> item.name();
        };
    }

    public static String formatActionType(Object actionType) {
        if (actionType == null) return "Recherche autonome";
        String s = actionType.toString().toUpperCase();
        return switch (s) {
            case "MOVE" -> "Déplacement & Orientation";
            case "FORAGE" -> "Récolte & Recherche";
            case "RETURN_HOME" -> "Retour à la colonie (Homing)";
            case "DEPOSIT_FOOD" -> "Dépôt de nourriture au grenier";
            case "DEPOSIT_PHEROMONE" -> "Marquage phéromonal";
            case "ATTACK" -> "Combat & Attaque défensive";
            case "FLEE" -> "Fuite & Évitement du danger";
            case "GROOM" -> "Toilettage social (Allogrooming)";
            case "NURSE", "TEND_BROOD" -> "Soins et alimentation du couvain";
            case "REST" -> "Repos & Économie métabolique";
            case "EXPLORE" -> "Exploration libre";
            case "FOLLOW_TRAIL" -> "Suivi de piste phéromonale";
            case "COMMUNICATE" -> "Antennation & Trophallaxie";
            case "LAY_EGG" -> "Ponte d'ovocytes (Reine)";
            case "DEFEND_PATROL" -> "Patrouille sentinelle";
            case "DIG" -> "Excavation de galeries";
            default -> actionType.toString();
        };
    }

    public static String formatNodeType(Object type) {
        if (type == null) return "Chambre Standard";
        String s = type.toString().toUpperCase();
        I18nManager i18n = I18nManager.getInstance();
        if (s.contains("ENTRANCE") || s.contains("ENTREE")) return localizedOrFallback(i18n, "chamber.entrance", "🚪 Entrée Principale / Dôme");
        if (s.contains("QUEEN") || s.contains("ROYAL")) return localizedOrFallback(i18n, "chamber.royal", "👑 Chambre Royale & Ponte");
        if (s.contains("NURSERY") || s.contains("BROOD") || s.contains("COUVAIN")) return localizedOrFallback(i18n, "chamber.nursery", "🥚 Couvain & Pouponnière");
        if (s.contains("FOOD") || s.contains("STORAGE") || s.contains("GRENIER")) return localizedOrFallback(i18n, "chamber.food", "🌾 Grenier à Graines & Réserves");
        if (s.contains("FUNGUS") || s.contains("CHAMPIGNON")) return localizedOrFallback(i18n, "chamber.fungus", "🍄 Chambre à Meules Fongiques");
        if (s.contains("WASTE") || s.contains("DUMP") || s.contains("DEPOTOIR")) return localizedOrFallback(i18n, "chamber.waste", "🗑️ Dépotoir & Décharge");
        if (s.contains("VENTILATION") || s.contains("CHIMNEY")) return localizedOrFallback(i18n, "chamber.vent", "🌪️ Puits d'Aération & Cheminée");
        if (s.contains("JUNCTION") || s.contains("TUNNEL") || s.contains("GALERIE")) return localizedOrFallback(i18n, "chamber.junction", "🔀 Jonction & Galerie de Transit");
        return type.toString();
    }

    public static String buildAntAiTooltip(EntityRef ant) {
        String rawBehaviors = ant.getActiveBehaviorsSummary();
        return String.format(
            "🧠 IA - État Cognitif : %s\n" +
            "💼 Tâche / Rôle Assigné : %s\n" +
            "⚡ Action en cours : %s\n" +
            "📋 Capacités & Comportements IA Actifs :\n  • %s\n" +
            "🧬 Profil Éthologique : %s",
            ant.getState() != null ? ant.getState() : "PATROUILLE",
            formatJob(ant.getJob()),
            ant.getCachedAction() != null && ant.getCachedAction().type() != null ? formatActionType(ant.getCachedAction().type()) : "Recherche autonome",
            (rawBehaviors != null && !rawBehaviors.isBlank()) ? rawBehaviors.replace(";", "\n  • ") : "Patrouille & navigation standard",
            ant.getSpecies() != null ? (ant.getSpecies().getCommonName() != null ? ant.getSpecies().getCommonName() : ant.getSpecies().getScientificName()) : "Standard"
        );
    }

    public static String buildPredatorAiTooltip(Predator predator, String targetName) {
        return String.format(
            "🧠 IA - État Décisionnel : %s\n" +
            "🎯 Cible Verrouillée : %s\n" +
            "🏹 Tactique de Chasse IA : %s\n" +
            "👁️ Rayon de Perception Sensorielle : %.1f m\n" +
            "🕸️ Piège / Embuscade IA : %s\n" +
            "⚡ Vitesse de Traque IA : %.1f m/s",
            predator.getState(),
            targetName,
            predator.getType().getHuntingStyle(),
            predator.getType().getVisionRange(),
            predator.isTrapBuilt() ? "Posé & Actif" : "En prospection",
            predator.getType().getBaseSpeed()
        );
    }

    public static ChamberOccupantStats computeChamberOccupants(TunnelNetwork.TunnelNode node, Colony colony) {
        int occupants = 0;
        int queens = 0, workers = 0, soldiers = 0, males = 0;
        if (colony != null) {
            for (EntityRef ind : colony.getLivingIndividuals()) {
                double dist = Math.hypot(ind.getX() - node.x(), Math.hypot(ind.getY() - node.y(), ind.getZ() - node.z()));
                if (dist <= Math.max(node.radiusX(), node.radiusZ()) * 1.5) {
                    occupants++;
                    if (ind.getCaste() == Caste.QUEEN) queens++;
                    else if (ind.getCaste() == Caste.SOLDIER) soldiers++;
                    else if (ind.getCaste() == Caste.MALE) males++;
                    else workers++;
                }
            }
        }
        return new ChamberOccupantStats(occupants, queens, workers, soldiers, males);
    }

    public record ChamberOccupantStats(int total, int queens, int workers, int soldiers, int males) {}
}
